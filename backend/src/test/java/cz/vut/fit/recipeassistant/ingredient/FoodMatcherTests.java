package cz.vut.fit.recipeassistant.ingredient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.StringReader;
import java.util.Map;

import org.junit.jupiter.api.Test;

import cz.vut.fit.recipeassistant.ingredient.FoodMatcher.FoodMatch;

/** Uses a few made-up food IDs with real USDA names. */
class FoodMatcherTests {

	private static final Map<Long, String> FOODS = Map.of(
			1L, "Butter, without salt",
			2L, "Onions, raw",
			3L, "Spices, pepper, black",
			4L, "Bologna, beef",
			5L, "Beef, ground, 80% lean meat / 20% fat, raw",
			6L, "Peppers, banana, raw",
			7L, "Oil, spotted seal (Alaska Native)",
			8L, "OLIVE GARDEN, cheese ravioli with marinara sauce",
			9L, "Couscous, dry");

	private static final String ALIASES = """
			# comment
			Butter, without salt | unsalted butter; sweet butter
			Onions, raw | onion; red onion
			Spices, pepper, black | pepper; black pepper
			""";

	private final FoodMatcher matcher = new FoodMatcher(readAliases(ALIASES), FOODS);

	@Test
	void findsAliasAfterNormalizing() {
		assertThat(matcher.match("Red Onions")).contains(new FoodMatch(2, FoodMatcher.ALIAS_CONFIDENCE));
		assertThat(matcher.match("unsalted butter")).contains(new FoodMatch(1, FoodMatcher.ALIAS_CONFIDENCE));
	}

	@Test
	void dropsLeadingWordsWithLowerConfidence() {
		FoodMatch match = matcher.match("large sweet onions").orElseThrow();
		assertThat(match.foodId()).isEqualTo(2);
		assertThat(match.confidence()).isLessThan(FoodMatcher.ALIAS_CONFIDENCE);
	}

	@Test
	void doesNotTurnEveryPepperIntoBlackPepper() {
		// "pepper" alone is black pepper, but "banana pepper" must be found by the word search
		assertThat(matcher.match("banana peppers").map(FoodMatch::foodId)).contains(6L);
	}

	@Test
	void wordSearchPrefersFoodNamedByTheIngredient() {
		// Both names contain "beef"; the one that starts with Beef wins.
		assertThat(matcher.match("beef").map(FoodMatch::foodId)).contains(5L);
		FoodMatch couscous = matcher.match("couscous").orElseThrow();
		assertThat(couscous.foodId()).isEqualTo(9);
		assertThat(couscous.confidence()).isBetween(0.4f, 0.6f);
	}

	@Test
	void skipsAlaskaNativeAndBrandedFoods() {
		assertThat(matcher.match("seal oil")).isEmpty();
		assertThat(matcher.match("cheese ravioli")).isEmpty();
		assertThat(matcher.match("")).isEmpty();
	}

	@Test
	void rejectsUnknownUsdaNameInAliasFile() {
		assertThatThrownBy(() -> readAliases("Butter, unsalted | butter"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("Butter, unsalted");
	}

	@Test
	void rejectsAliasUsedForTwoFoods() {
		assertThatThrownBy(() -> readAliases("Onions, raw | onion\nButter, without salt | onions"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("onions");
	}

	@Test
	void makesKeys() {
		assertThat(FoodMatcher.key("Confectioners' Sugar")).isEqualTo("confectioner sugar");
		assertThat(FoodMatcher.key("all-purpose flour")).isEqualTo("all purpose flour");
		assertThat(FoodMatcher.key("Tomatoes")).isEqualTo("tomato");
		assertThat(FoodMatcher.key("berries")).isEqualTo("berry");
		assertThat(FoodMatcher.key("peaches")).isEqualTo("peach");
		assertThat(FoodMatcher.key("watercress")).isEqualTo("watercress");
		assertThat(FoodMatcher.key("Jalapeño")).isEqualTo("jalapeno");
	}

	private static Map<String, Long> readAliases(String text) {
		Map<String, Long> ids = Map.of("Butter, without salt", 1L, "Onions, raw", 2L, "Spices, pepper, black", 3L);
		try {
			return FoodMatcher.readAliases(new StringReader(text), ids);
		}
		catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
