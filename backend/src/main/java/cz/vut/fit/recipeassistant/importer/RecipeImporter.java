package cz.vut.fit.recipeassistant.importer;

import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

/**
 * Imports recipes by joining two datasets on the Food.com recipe ID:
 * <ul>
 * <li><b>Food.com</b> ({@code recipes.csv}) gives the title, servings, total time, category,
 * keywords and Food.com's own calories per serving. Its ingredient quantities have lost their
 * units ("4" instead of "4 cups"), so they are not used.</li>
 * <li><b>RecipeNLG</b> ({@code RecipeNLG_dataset.csv}) gives the full ingredient lines
 * ("4 cups blueberries") and the directions. Its {@code link} column contains the Food.com
 * URL, which ends with the recipe ID.</li>
 * </ul>
 * Ingredient lines are stored as raw text only; the ingredient parser fills in food, unit and
 * grams later. Only recipes with servings are imported, because nutrition is shown per serving.
 */
@Component
public class RecipeImporter {

	static final String SOURCE_DATASET = "Food.com";

	private static final Logger log = LoggerFactory.getLogger(RecipeImporter.class);

	// "www.food.com/recipe/haluski-407129" -> 407129
	private static final Pattern FOOD_COM_LINK = Pattern.compile("^(?:https?://)?www\\.food\\.com/recipe/.*-(\\d+)/?$");

	// Food.com stores lists in R syntax: c("Dessert", "Easy"). This finds each quoted value.
	private static final Pattern QUOTED = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");

	// Keywords that name a cuisine. Specific ones win over broad regions ("Indian" over "Asian").
	private static final List<String> CUISINES = List.of("Chinese", "Indian", "Thai", "Japanese", "Korean",
			"Vietnamese", "Indonesian", "Filipino", "Pakistani", "Lebanese", "Turkish", "Egyptian", "Moroccan",
			"Greek", "Italian", "French", "Spanish", "Portuguese", "German", "Czech", "Polish", "Hungarian",
			"Russian", "Scandinavian", "Swiss", "Dutch", "Belgian", "English", "Scottish", "Irish", "Mexican",
			"Tex Mex", "Brazilian", "Cuban", "Caribbean", "Hawaiian", "Canadian", "Southwestern U.S.",
			"Middle Eastern", "African", "Asian", "European", "South American", "Australian");

	private static final CSVFormat CSV = CSVFormat.DEFAULT.builder()
			.setHeader()
			.setSkipHeaderRecord(true)
			.setAllowMissingColumnNames(true) // RecipeNLG's first column has no name
			.get();

	private final JdbcTemplate jdbc;
	private final JsonMapper json = JsonMapper.builder().build();

	public RecipeImporter(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public record Result(int foodComWithServings, int matched, int inserted, int alreadyPresent,
			int skipped, int ingredientLines) {
	}

	/** The fields we take from Food.com. */
	record FoodComRecipe(String title, int servings, Integer totalTimeMin, String category,
			List<String> keywords, BigDecimal kcalPerServing) {
	}

	/**
	 * @param limit maximum number of matched recipes to import (recipes already in the
	 *              database count too, so running the import again does not add more)
	 */
	@Transactional
	public Result importFrom(Path foodComFile, Path recipeNlgFile, int limit) throws IOException {
		log.info("Reading Food.com recipes from {}", foodComFile.toAbsolutePath());
		Map<String, FoodComRecipe> foodCom = readFoodCom(foodComFile);
		log.info("{} Food.com recipes have servings; joining with RecipeNLG from {}", foodCom.size(),
				recipeNlgFile.toAbsolutePath());

		Map<String, Long> tagIds = loadTagIds();
		List<Object[]> ingredientRows = new ArrayList<>();
		List<Object[]> tagRows = new ArrayList<>();
		int matched = 0;
		int inserted = 0;
		int alreadyPresent = 0;
		int skipped = 0;
		int ingredientLines = 0;

		try (Reader reader = Files.newBufferedReader(recipeNlgFile); CSVParser parser = CSV.parse(reader)) {
			for (CSVRecord row : parser) {
				if (matched >= limit) {
					break;
				}
				Matcher link = FOOD_COM_LINK.matcher(row.get("link"));
				if (!link.matches()) {
					continue;
				}
				String recipeId = link.group(1);
				FoodComRecipe info = foodCom.get(recipeId);
				if (info == null) {
					continue;
				}

				List<String> ingredients = nonBlank(json.readValue(row.get("ingredients"), String[].class));
				List<String> directions = nonBlank(json.readValue(row.get("directions"), String[].class));
				if (ingredients.size() < 2 || directions.isEmpty()) {
					skipped++;
					continue;
				}
				matched++;

				Long id = insertRecipe(recipeId, info, String.join("\n", directions), "https://" + row.get("link"));
				if (id == null) {
					alreadyPresent++;
					continue;
				}
				inserted++;

				for (String line : ingredients) {
					ingredientRows.add(new Object[] { id, line });
				}
				ingredientLines += ingredients.size();
				if (info.category() != null) {
					tagRows.add(new Object[] { id, tagId(tagIds, info.category(), "category") });
				}
				for (String keyword : info.keywords()) {
					tagRows.add(new Object[] { id, tagId(tagIds, keyword, "keyword") });
				}

				if (ingredientRows.size() >= 5_000) {
					flush(ingredientRows, tagRows);
					log.info("... {} recipes imported", inserted);
				}
			}
		}
		flush(ingredientRows, tagRows);

		Result result = new Result(foodCom.size(), matched, inserted, alreadyPresent, skipped, ingredientLines);
		log.info("Recipe import finished: {}", result);
		return result;
	}

	private Map<String, FoodComRecipe> readFoodCom(Path file) throws IOException {
		Map<String, FoodComRecipe> recipes = new HashMap<>();
		try (Reader reader = Files.newBufferedReader(file); CSVParser parser = CSV.parse(reader)) {
			for (CSVRecord row : parser) {
				BigDecimal servings = parseNumber(row.get("RecipeServings"));
				// Servings must be a whole positive number; recipes with "NA" are left out.
				if (servings == null || servings.signum() <= 0 || servings.stripTrailingZeros().scale() > 0) {
					continue;
				}
				recipes.put(row.get("RecipeId"), new FoodComRecipe(
						truncate(row.get("Name"), 255),
						servings.intValueExact(),
						parseMinutes(row.get("TotalTime")),
						truncateOrNull(row.get("RecipeCategory"), 50),
						parseRList(row.get("Keywords")),
						parseNumber(row.get("Calories"))));
			}
		}
		return recipes;
	}

	/** @return the new recipe ID, or null when the recipe is already in the database */
	private Long insertRecipe(String recipeId, FoodComRecipe info, String instructions, String url) {
		List<Long> ids = jdbc.queryForList("""
				INSERT INTO recipes (title, instructions, servings, total_time_min, cuisine,
				                     source_dataset, source_ref, source_url, source_kcal_per_serving)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
				ON CONFLICT (source_dataset, source_ref) DO NOTHING
				RETURNING id
				""", Long.class, info.title(), instructions, info.servings(), info.totalTimeMin(),
				cuisineOf(info.keywords()), SOURCE_DATASET, recipeId, url, info.kcalPerServing());
		return ids.isEmpty() ? null : ids.get(0);
	}

	private void flush(List<Object[]> ingredientRows, List<Object[]> tagRows) {
		jdbc.batchUpdate("INSERT INTO recipe_ingredients (recipe_id, raw_text) VALUES (?, ?)", ingredientRows);
		jdbc.batchUpdate("INSERT INTO recipe_tags (recipe_id, tag_id) VALUES (?, ?) ON CONFLICT DO NOTHING", tagRows);
		ingredientRows.clear();
		tagRows.clear();
	}

	private Map<String, Long> loadTagIds() {
		Map<String, Long> ids = new HashMap<>();
		jdbc.query("SELECT id, name, type FROM tags", rs -> {
			ids.put(tagKey(rs.getString("name"), rs.getString("type")), rs.getLong("id"));
		});
		return ids;
	}

	/** Returns the ID of the tag, creating the tag the first time it is seen. */
	private Long tagId(Map<String, Long> cache, String name, String type) {
		String tagName = truncate(name, 50);
		return cache.computeIfAbsent(tagKey(tagName, type), key -> {
			jdbc.update("INSERT INTO tags (name, type) VALUES (?, ?) ON CONFLICT DO NOTHING", tagName, type);
			return jdbc.queryForObject("SELECT id FROM tags WHERE name = ? AND type = ?", Long.class, tagName, type);
		});
	}

	private static String tagKey(String name, String type) {
		return type + ":" + name;
	}

	static String cuisineOf(List<String> keywords) {
		for (String cuisine : CUISINES) {
			if (keywords.contains(cuisine)) {
				return cuisine;
			}
		}
		return null;
	}

	/** c("Dessert", "Easy") -> [Dessert, Easy]; "Dessert" -> [Dessert]; NA -> [] */
	static List<String> parseRList(String value) {
		Set<String> items = new LinkedHashSet<>(); // also removes duplicates
		if (value != null && !value.equals("NA")) {
			Matcher m = QUOTED.matcher(value);
			while (m.find()) {
				items.add(m.group(1).replace("\\\"", "\""));
			}
			if (items.isEmpty() && !value.isBlank()) {
				items.add(value.trim());
			}
		}
		items.removeIf(String::isBlank);
		return List.copyOf(items);
	}

	/** ISO-8601 duration from Food.com, e.g. "PT1H30M" -> 90. */
	static Integer parseMinutes(String value) {
		if (value == null || value.isBlank() || value.equals("NA")) {
			return null;
		}
		try {
			return Math.toIntExact(Duration.parse(value).toMinutes());
		}
		catch (DateTimeParseException | ArithmeticException e) {
			return null;
		}
	}

	private static BigDecimal parseNumber(String value) {
		if (value == null || value.isBlank() || value.equals("NA")) {
			return null;
		}
		try {
			return new BigDecimal(value);
		}
		catch (NumberFormatException e) {
			return null;
		}
	}

	private static List<String> nonBlank(String[] values) {
		List<String> result = new ArrayList<>();
		for (String v : values) {
			if (v != null && !v.isBlank()) {
				result.add(v.trim());
			}
		}
		return result;
	}

	private static String truncate(String value, int maxLength) {
		return value.length() <= maxLength ? value : value.substring(0, maxLength);
	}

	private static String truncateOrNull(String value, int maxLength) {
		return value == null || value.isBlank() || value.equals("NA") ? null : truncate(value.trim(), maxLength);
	}
}
