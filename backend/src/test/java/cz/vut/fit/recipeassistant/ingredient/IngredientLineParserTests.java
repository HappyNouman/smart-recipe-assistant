package cz.vut.fit.recipeassistant.ingredient;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import cz.vut.fit.recipeassistant.ingredient.IngredientLineParser.ParsedLine;

/** The lines below are real lines from RecipeNLG. */
class IngredientLineParserTests {

	@ParameterizedTest(name = "{0}")
	@CsvSource(delimiter = '|', nullValues = "-", textBlock = """
			2 1/2 cups all-purpose flour                          | 2.5   | cup   | all-purpose flour
			1/4 teaspoon ginger                                   | 0.25  | tsp   | ginger
			4 eggs                                                | 4     | -     | eggs
			2 large eggs                                          | 2     | large | eggs
			1/2 medium onion, diced                               | 0.5   | medium| onion
			30 g butter                                           | 30    | g     | butter
			2 garlic cloves, peeled and chopped                   | 2     | -     | garlic cloves
			1 pinch salt                                          | 1     | pinch | salt
			salt                                                  | -     | -     | salt
			salt and pepper                                       | -     | -     | salt and pepper
			12 -16 cups water                                     | 14    | cup   | water
			1 (1 ounce) package ranch dressing mix                | 1     | oz    | ranch dressing mix
			2 (175 g) cartons balkan style yogurt (I use plain)   | 350   | g     | balkan style yogurt
			1 (1 1/4 ounce) packet onion soup mix                 | 1.25  | oz    | onion soup mix
			1 lb pinto beans or 1 lb black beans                  | 1     | lb    | pinto beans
			1/4 cup orange juice, freshly squeezed                | 0.25  | cup   | orange juice
			1 cup cream (or 1/2 cup half-and-half and 1/2 cup milk)| 1    | cup   | cream
			4 cups chopped or torn stale bread (about 1/2 pound)  | 4     | cup   | torn stale bread
			1 1/2 liters water                                    | 1.5   | l     | water
			3 tbsp. olive oil                                     | 3     | tbsp  | olive oil
			8 ounces fresh mushrooms                              | 8     | oz    | mushrooms
			1 cup of sugar                                        | 1     | cup   | sugar
			1-1/2 teaspoons vanilla                               | 1.5   | tsp   | vanilla
			½ cup milk                                            | 0.5   | cup   | milk
			2 stalks celery, diced                                | 2     | stalk | celery
			1 large                                               | 1     | -     | large
			""")
	void parsesLine(String line, BigDecimal quantity, String unit, String name) {
		ParsedLine parsed = IngredientLineParser.parse(line);

		if (quantity == null) {
			assertThat(parsed.quantity()).isNull();
		}
		else {
			assertThat(parsed.quantity()).isEqualByComparingTo(quantity);
		}
		assertThat(parsed.unit()).isEqualTo(unit);
		assertThat(parsed.name()).isEqualTo(name);
	}
}
