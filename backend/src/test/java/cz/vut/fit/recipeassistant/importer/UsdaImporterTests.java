package cz.vut.fit.recipeassistant.importer;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import cz.vut.fit.recipeassistant.food.Food;
import cz.vut.fit.recipeassistant.food.FoodPortion;
import cz.vut.fit.recipeassistant.food.FoodPortionRepository;
import cz.vut.fit.recipeassistant.food.FoodRepository;

/**
 * Imports the small sample in src/test/resources/usda-sample (3 foods, 6 portions).
 * The test transaction is rolled back afterwards.
 */
@SpringBootTest
@Transactional
class UsdaImporterTests {

	private static final Path SAMPLE = Path.of("src/test/resources/usda-sample");

	@Autowired
	private UsdaImporter importer;

	@Autowired
	private FoodRepository foodRepository;

	@Autowired
	private FoodPortionRepository foodPortionRepository;

	@Test
	void importsFoodsWithNutrientsAndPortions() throws Exception {
		UsdaImporter.Result result = importer.importFrom(SAMPLE);

		// The third food has no energy value, so it is skipped.
		assertThat(result.foodsInFile()).isEqualTo(3);
		assertThat(result.foodsInserted()).isEqualTo(2);
		assertThat(result.foodsSkipped()).isEqualTo(1);

		Food butter = foodRepository.findBySourceAndSourceRef("USDA", "990001").orElseThrow();
		assertThat(butter.getName()).isEqualTo("Butter, salted");
		assertThat(butter.getKcalPer100g()).isEqualByComparingTo("717");
		assertThat(butter.getFatG()).isEqualByComparingTo("81.11");
		assertThat(butter.getFiberG()).isEqualByComparingTo("0");

		Food egg = foodRepository.findBySourceAndSourceRef("USDA", "990002").orElseThrow();
		assertThat(egg.getFiberG()).isNull();
		assertThat(egg.getSugarG()).isNull();

		assertThat(foodRepository.findBySourceAndSourceRef("USDA", "990003")).isEmpty();

		// Butter: cup + tbsp ("pat" is unknown). Egg: large ("oz" is a mass unit, not needed).
		List<FoodPortion> butterPortions = foodPortionRepository.findByFood(butter);
		assertThat(butterPortions).extracting(p -> p.getUnit().getName()).containsExactlyInAnyOrder("cup", "tbsp");
		assertThat(foodPortionRepository.findByFood(egg)).singleElement()
				.satisfies(p -> {
					assertThat(p.getUnit().getName()).isEqualTo("large");
					assertThat(p.getGrams()).isEqualByComparingTo("50");
				});
	}

	@Test
	void runningTwiceCreatesNoDuplicates() throws Exception {
		importer.importFrom(SAMPLE);
		UsdaImporter.Result second = importer.importFrom(SAMPLE);

		assertThat(second.foodsInserted()).isZero();
		Food butter = foodRepository.findBySourceAndSourceRef("USDA", "990001").orElseThrow();
		assertThat(foodPortionRepository.findByFood(butter)).hasSize(2);
	}
}
