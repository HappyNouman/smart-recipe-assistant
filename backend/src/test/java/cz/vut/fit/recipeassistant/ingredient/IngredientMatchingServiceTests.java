package cz.vut.fit.recipeassistant.ingredient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import cz.vut.fit.recipeassistant.ingredient.IngredientLineMatcher.MatchedLine;

/**
 * Runs the matcher against the real USDA foods in the database. These tests are skipped
 * when USDA has not been imported yet (see README, "Datasets").
 */
@SpringBootTest
class IngredientMatchingServiceTests {

	@Autowired
	private IngredientMatchingService service;

	@Autowired
	private JdbcTemplate jdbc;

	private IngredientLineMatcher matcher;

	@BeforeEach
	void createMatcher() throws Exception {
		Integer usdaFoods = jdbc.queryForObject("SELECT count(*) FROM foods WHERE source = 'USDA'", Integer.class);
		assumeTrue(usdaFoods != null && usdaFoods > 1000, "USDA foods are not imported");
		// Also checks that every USDA name in aliases.txt exists.
		matcher = service.createMatcher();
	}

	@Test
	void matchesCommonLines() {
		assertLine("2 1/2 cups all-purpose flour", "Wheat flour, white, all-purpose, enriched, bleached", "312.5");
		assertLine("2 large eggs", "Egg, whole, raw, fresh", "100");
		assertLine("1/2 cup butter", "Butter, salted", "113.5");
		assertLine("1 medium onion, diced", "Onions, raw", "110");
		assertLine("3 garlic cloves, minced", "Garlic, raw", "9");
		assertLine("1 (15 ounce) can black beans, drained", "Beans, black, mature seeds, canned, low sodium", "425.2");
	}

	@Test
	void keepsLinesWithoutQuantityWithoutWeight() {
		MatchedLine salt = matcher.match("salt and pepper");
		assertThat(foodName(salt)).isEqualTo("Salt, table");
		assertThat(salt.grams()).isNull();
	}

	@Test
	void doesNotMatchHeadings() {
		assertThat(matcher.match("For the sauce:").foodId()).isNull();
		assertThat(matcher.match("Filling").foodId()).isNull();
		assertThat(matcher.match("TOPPINGS").foodId()).isNull();
		assertThat(matcher.match("Filling").confidence()).isZero();
	}

	private void assertLine(String line, String usdaName, String grams) {
		MatchedLine m = matcher.match(line);
		assertThat(foodName(m)).as(line).isEqualTo(usdaName);
		assertThat(m.grams()).as(line).isEqualByComparingTo(grams);
	}

	private String foodName(MatchedLine m) {
		return m.foodId() == null ? null
				: jdbc.queryForObject("SELECT name FROM foods WHERE id = ?", String.class, m.foodId());
	}
}
