package cz.vut.fit.recipeassistant.importer;

import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Imports foods and portion weights from the USDA FoodData Central "SR Legacy" CSV download.
 * <p>
 * Files used from the download folder:
 * <ul>
 * <li>{@code food.csv} – one row per food (fdc_id, description)</li>
 * <li>{@code food_nutrient.csv} – nutrient amounts per 100 g (fdc_id, nutrient_id, amount)</li>
 * <li>{@code food_portion.csv} – household measures, e.g. 1 cup = 227 g</li>
 * </ul>
 * The import can be run again: foods that already exist are skipped, and the portions of
 * USDA foods are replaced.
 * <p>
 * Plain JDBC batches are used instead of JPA because inserting thousands of rows one by one
 * through Hibernate would be much slower.
 */
@Component
public class UsdaImporter {

	static final String SOURCE = "USDA";

	// Nutrient IDs from nutrient.csv
	private static final String KCAL = "1008";
	private static final String PROTEIN = "1003";
	private static final String CARBS = "1005";
	private static final String FAT = "1004";
	private static final String FIBER = "1079";
	private static final String SUGAR = "2000";
	private static final List<String> NUTRIENT_IDS = List.of(KCAL, PROTEIN, CARBS, FAT, FIBER, SUGAR);

	private static final CSVFormat CSV = CSVFormat.DEFAULT.builder()
			.setHeader()
			.setSkipHeaderRecord(true)
			.get();

	private static final Logger log = LoggerFactory.getLogger(UsdaImporter.class);

	private final JdbcTemplate jdbc;

	public UsdaImporter(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public record Result(int foodsInFile, int foodsInserted, int foodsSkipped, int portionsInserted,
			int portionsSkipped) {
	}

	@Transactional
	public Result importFrom(Path folder) throws IOException {
		log.info("Importing USDA foods from {}", folder.toAbsolutePath());

		Map<String, Map<String, BigDecimal>> nutrients = readNutrients(folder.resolve("food_nutrient.csv"));
		FoodCounts foods = importFoods(folder.resolve("food.csv"), nutrients);
		PortionCounts portions = importPortions(folder.resolve("food_portion.csv"));

		Result result = new Result(foods.inFile, foods.inserted, foods.skipped, portions.inserted, portions.skipped);
		log.info("USDA import finished: {}", result);
		return result;
	}

	/** Reads only the six nutrients we store: fdc_id -> (nutrient_id -> amount per 100 g). */
	private Map<String, Map<String, BigDecimal>> readNutrients(Path file) throws IOException {
		Map<String, Map<String, BigDecimal>> byFood = new HashMap<>();
		forEachRecord(file, row -> {
			String nutrientId = row.get("nutrient_id");
			if (NUTRIENT_IDS.contains(nutrientId)) {
				byFood.computeIfAbsent(row.get("fdc_id"), id -> new HashMap<>())
						.put(nutrientId, new BigDecimal(row.get("amount")));
			}
		});
		return byFood;
	}

	private record FoodCounts(int inFile, int inserted, int skipped) {
	}

	private FoodCounts importFoods(Path file, Map<String, Map<String, BigDecimal>> nutrients) throws IOException {
		List<Object[]> rows = new ArrayList<>();
		int[] skipped = { 0 };
		forEachRecord(file, row -> {
			Map<String, BigDecimal> n = nutrients.getOrDefault(row.get("fdc_id"), Map.of());
			// kcal, protein, carbs and fat are required (NOT NULL); fiber and sugar may be missing.
			if (!n.keySet().containsAll(List.of(KCAL, PROTEIN, CARBS, FAT))) {
				skipped[0]++;
				return;
			}
			rows.add(new Object[] { truncate(row.get("description"), 255), SOURCE, row.get("fdc_id"),
					n.get(KCAL), n.get(PROTEIN), n.get(CARBS), n.get(FAT), n.get(FIBER), n.get(SUGAR) });
		});

		int[] results = jdbc.batchUpdate("""
				INSERT INTO foods (name, source, source_ref, kcal_per_100g, protein_g, carbs_g, fat_g, fiber_g, sugar_g)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
				ON CONFLICT (source, source_ref) DO NOTHING
				""", rows, new int[] { Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.NUMERIC,
				Types.NUMERIC, Types.NUMERIC, Types.NUMERIC, Types.NUMERIC, Types.NUMERIC });

		return new FoodCounts(rows.size() + skipped[0], countUpdated(results), skipped[0]);
	}

	private record PortionCounts(int inserted, int skipped) {
	}

	private PortionCounts importPortions(Path file) throws IOException {
		Map<String, Long> foodIds = new HashMap<>();
		jdbc.query("SELECT id, source_ref FROM foods WHERE source = ?",
				rs -> {
					foodIds.put(rs.getString("source_ref"), rs.getLong("id"));
				}, SOURCE);
		Map<String, Long> unitIds = new HashMap<>();
		jdbc.query("SELECT id, name FROM units", rs -> {
			unitIds.put(rs.getString("name"), rs.getLong("id"));
		});

		List<Object[]> rows = new ArrayList<>();
		int[] skipped = { 0 };
		forEachRecord(file, row -> {
			Long foodId = foodIds.get(row.get("fdc_id"));
			Long unitId = unitIds.get(UsdaPortionUnits.unitNameFor(row.get("modifier")));
			BigDecimal amount = parseOrNull(row.get("amount"));
			BigDecimal grams = parseOrNull(row.get("gram_weight"));
			if (foodId == null || unitId == null || !isPositive(amount) || !isPositive(grams)) {
				skipped[0]++;
				return;
			}
			rows.add(new Object[] { foodId, unitId, amount, grams });
		});

		// Replace the portions of all USDA foods, so running the import twice gives no duplicates.
		jdbc.update("DELETE FROM food_portions WHERE food_id IN (SELECT id FROM foods WHERE source = ?)", SOURCE);
		int[] results = jdbc.batchUpdate(
				"INSERT INTO food_portions (food_id, unit_id, amount, grams) VALUES (?, ?, ?, ?)", rows);

		return new PortionCounts(countUpdated(results), skipped[0]);
	}

	private static void forEachRecord(Path file, Consumer<CSVRecord> action) throws IOException {
		try (Reader reader = Files.newBufferedReader(file); CSVParser parser = CSV.parse(reader)) {
			for (CSVRecord row : parser) {
				action.accept(row);
			}
		}
	}

	private static int countUpdated(int[] results) {
		int count = 0;
		for (int r : results) {
			if (r > 0) {
				count += r;
			}
		}
		return count;
	}

	private static BigDecimal parseOrNull(String value) {
		return value == null || value.isBlank() ? null : new BigDecimal(value);
	}

	private static boolean isPositive(BigDecimal value) {
		return value != null && value.signum() > 0;
	}

	private static String truncate(String value, int maxLength) {
		return value.length() <= maxLength ? value : value.substring(0, maxLength);
	}
}
