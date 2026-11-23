package cz.vut.fit.recipeassistant.ingredient;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cz.vut.fit.recipeassistant.food.UnitType;
import cz.vut.fit.recipeassistant.ingredient.GramsCalculator.Portion;
import cz.vut.fit.recipeassistant.ingredient.GramsCalculator.UnitInfo;
import cz.vut.fit.recipeassistant.ingredient.IngredientLineMatcher.MatchedLine;

/**
 * Fills in food, unit, quantity, grams and match confidence for every ingredient line in the
 * database. Running it again recalculates all lines, so improvements to the parser or the
 * alias list are applied to recipes that were imported earlier.
 */
@Service
public class IngredientMatchingService {

	private static final Logger log = LoggerFactory.getLogger(IngredientMatchingService.class);

	private static final String ALIASES = "ingredients/aliases.txt";
	private static final int BATCH_SIZE = 5_000;

	private final JdbcTemplate jdbc;

	public IngredientMatchingService(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public record Result(int lines, int withFood, int withGrams, int fromAliases) {
	}

	/** Builds a matcher from the foods, units and portions currently in the database. */
	public IngredientLineMatcher createMatcher() throws IOException {
		Map<Long, String> foods = new HashMap<>();
		Map<String, Long> foodIdsByName = new HashMap<>();
		jdbc.query("SELECT id, name FROM foods ORDER BY id", rs -> {
			foods.put(rs.getLong("id"), rs.getString("name"));
			foodIdsByName.putIfAbsent(rs.getString("name"), rs.getLong("id"));
		});

		Map<String, Long> aliases;
		try (Reader reader = new InputStreamReader(new ClassPathResource(ALIASES).getInputStream(),
				StandardCharsets.UTF_8)) {
			aliases = FoodMatcher.readAliases(reader, foodIdsByName);
		}

		Map<Long, UnitInfo> unitsById = new HashMap<>();
		Map<String, UnitInfo> unitsByName = new HashMap<>();
		jdbc.query("SELECT id, name, type, to_grams, to_ml FROM units", rs -> {
			UnitInfo unit = new UnitInfo(rs.getLong("id"), rs.getString("name"), UnitType.valueOf(rs.getString("type")),
					rs.getBigDecimal("to_grams"), rs.getBigDecimal("to_ml"));
			unitsById.put(unit.id(), unit);
			unitsByName.put(unit.name(), unit);
		});

		Map<Long, List<Portion>> portions = new HashMap<>();
		jdbc.query("SELECT food_id, unit_id, amount, grams FROM food_portions ORDER BY id", rs -> {
			portions.computeIfAbsent(rs.getLong("food_id"), id -> new ArrayList<>())
					.add(new Portion(unitsById.get(rs.getLong("unit_id")), rs.getBigDecimal("amount"),
							rs.getBigDecimal("grams")));
		});

		log.info("Ingredient matcher ready: {} foods, {} aliases, {} foods with portions", foods.size(),
				aliases.size(), portions.size());
		return new IngredientLineMatcher(new FoodMatcher(aliases, foods), unitsByName, portions);
	}

	@Transactional
	public Result matchAll() throws IOException {
		IngredientLineMatcher matcher = createMatcher();

		List<Object[]> lines = jdbc.query("SELECT id, raw_text FROM recipe_ingredients ORDER BY id",
				(rs, n) -> new Object[] { rs.getLong("id"), rs.getString("raw_text") });

		List<Object[]> updates = new ArrayList<>();
		int withFood = 0;
		int withGrams = 0;
		int fromAliases = 0;
		for (Object[] line : lines) {
			MatchedLine m = matcher.match((String) line[1]);
			if (m.foodId() != null) {
				withFood++;
			}
			if (m.grams() != null) {
				withGrams++;
			}
			if (m.confidence() >= FoodMatcher.ALIAS_CONFIDENCE) {
				fromAliases++;
			}
			updates.add(new Object[] { m.foodId(), m.unit() == null ? null : m.unit().id(), m.quantity(), m.grams(),
					m.confidence(), line[0] });
			if (updates.size() >= BATCH_SIZE) {
				save(updates);
			}
		}
		save(updates);

		Result result = new Result(lines.size(), withFood, withGrams, fromAliases);
		log.info("Ingredient matching finished: {}", result);
		return result;
	}

	private void save(List<Object[]> updates) {
		jdbc.batchUpdate("""
				UPDATE recipe_ingredients
				SET food_id = ?, unit_id = ?, quantity = ?, grams = ?, match_confidence = ?
				WHERE id = ?
				""", updates);
		updates.clear();
	}
}
