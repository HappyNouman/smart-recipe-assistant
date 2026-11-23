package cz.vut.fit.recipeassistant.importer;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import cz.vut.fit.recipeassistant.recipe.Recipe;
import cz.vut.fit.recipeassistant.recipe.RecipeIngredient;
import cz.vut.fit.recipeassistant.recipe.RecipeRepository;
import cz.vut.fit.recipeassistant.recipe.Tag;

/**
 * Imports the sample in src/test/resources/recipes-sample:
 * Food.com has 3 recipes (one without servings); RecipeNLG has 5 rows, of which 2 can be
 * joined (one is from cookbooks.com, one has no servings, one is not in the Food.com file).
 */
@SpringBootTest
@Transactional
class RecipeImporterTests {

	private static final Path FOOD_COM = Path.of("src/test/resources/recipes-sample/foodcom.csv");
	private static final Path RECIPE_NLG = Path.of("src/test/resources/recipes-sample/recipenlg.csv");

	@Autowired
	private RecipeImporter importer;

	@Autowired
	private RecipeRepository recipeRepository;

	@Test
	void joinsFoodComAndRecipeNlg() throws Exception {
		RecipeImporter.Result result = importer.importFrom(FOOD_COM, RECIPE_NLG, 100);

		assertThat(result.foodComWithServings()).isEqualTo(2);
		assertThat(result.matched()).isEqualTo(2);
		assertThat(result.inserted()).isEqualTo(2);
		assertThat(result.ingredientLines()).isEqualTo(5);

		Recipe biryani = recipeRepository.findBySourceDatasetAndSourceRef("Food.com", "99000001").orElseThrow();
		// From Food.com:
		assertThat(biryani.getTitle()).isEqualTo("Test Biryani");
		assertThat(biryani.getServings()).isEqualTo(6);
		assertThat(biryani.getTotalTimeMin()).isEqualTo(265);
		assertThat(biryani.getCuisine()).isEqualTo("Indian");
		assertThat(biryani.getSourceKcalPerServing()).isEqualByComparingTo("1110.7");
		assertThat(biryani.getTags()).extracting(Tag::getType, Tag::getName).containsExactlyInAnyOrder(
				org.assertj.core.groups.Tuple.tuple("category", "Chicken Breast"),
				org.assertj.core.groups.Tuple.tuple("keyword", "Chicken"),
				org.assertj.core.groups.Tuple.tuple("keyword", "Asian"),
				org.assertj.core.groups.Tuple.tuple("keyword", "Indian"));
		// From RecipeNLG (the blank line is dropped, JSON escapes are decoded):
		assertThat(biryani.getIngredients()).extracting(RecipeIngredient::getRawText)
				.containsExactly("1 tablespoon saffron", "4 teaspoons milk, warm", "salt");
		assertThat(biryani.getIngredients()).allSatisfy(line -> assertThat(line.getFood()).isNull());
		assertThat(biryani.getInstructions()).isEqualTo("Soak saffron in milk.\nCook at 275° for 1 hour.");
		assertThat(biryani.getSourceUrl()).isEqualTo("https://www.food.com/recipe/test-biryani-99000001");

		Recipe bread = recipeRepository.findBySourceDatasetAndSourceRef("Food.com", "99000002").orElseThrow();
		assertThat(bread.getTags()).extracting(Tag::getName).containsExactly("Breads");
		assertThat(bread.getCuisine()).isNull();

		assertThat(recipeRepository.findBySourceDatasetAndSourceRef("Food.com", "99000003")).isEmpty();
	}

	@Test
	void stopsAtLimit() throws Exception {
		RecipeImporter.Result result = importer.importFrom(FOOD_COM, RECIPE_NLG, 1);

		assertThat(result.inserted()).isEqualTo(1);
		assertThat(recipeRepository.findBySourceDatasetAndSourceRef("Food.com", "99000002")).isEmpty();
	}

	@Test
	void runningTwiceCreatesNoDuplicates() throws Exception {
		importer.importFrom(FOOD_COM, RECIPE_NLG, 100);
		RecipeImporter.Result second = importer.importFrom(FOOD_COM, RECIPE_NLG, 100);

		assertThat(second.inserted()).isZero();
		assertThat(second.alreadyPresent()).isEqualTo(2);
	}

	@Test
	void parsesFoodComFormats() {
		assertThat(RecipeImporter.parseRList("c(\"Dessert\", \"Low Protein\")")).containsExactly("Dessert", "Low Protein");
		assertThat(RecipeImporter.parseRList("\"Dessert\"")).containsExactly("Dessert");
		assertThat(RecipeImporter.parseRList("NA")).isEmpty();
		assertThat(RecipeImporter.parseMinutes("PT24H45M")).isEqualTo(1485);
		assertThat(RecipeImporter.parseMinutes("PT5M")).isEqualTo(5);
		assertThat(RecipeImporter.parseMinutes("NA")).isNull();
		assertThat(RecipeImporter.cuisineOf(List.of("Easy", "Asian", "Thai"))).isEqualTo("Thai");
	}
}
