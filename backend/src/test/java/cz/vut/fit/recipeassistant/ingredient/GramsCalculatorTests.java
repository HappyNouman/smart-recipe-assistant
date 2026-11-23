package cz.vut.fit.recipeassistant.ingredient;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import cz.vut.fit.recipeassistant.food.UnitType;
import cz.vut.fit.recipeassistant.ingredient.GramsCalculator.Portion;
import cz.vut.fit.recipeassistant.ingredient.GramsCalculator.UnitInfo;

/** Portion weights below are the real USDA values. */
class GramsCalculatorTests {

	private static final UnitInfo GRAM = new UnitInfo(1, "g", UnitType.MASS, BigDecimal.ONE, null);
	private static final UnitInfo OUNCE = new UnitInfo(2, "oz", UnitType.MASS, new BigDecimal("28.3495"), null);
	private static final UnitInfo TSP = new UnitInfo(3, "tsp", UnitType.VOLUME, null, new BigDecimal("4.9289"));
	private static final UnitInfo TBSP = new UnitInfo(4, "tbsp", UnitType.VOLUME, null, new BigDecimal("14.7868"));
	private static final UnitInfo CUP = new UnitInfo(5, "cup", UnitType.VOLUME, null, new BigDecimal("236.5882"));
	private static final UnitInfo LARGE = new UnitInfo(6, "large", UnitType.COUNT, null, null);
	private static final UnitInfo MEDIUM = new UnitInfo(7, "medium", UnitType.COUNT, null, null);
	private static final UnitInfo CLOVE = new UnitInfo(8, "clove", UnitType.COUNT, null, null);
	private static final UnitInfo SPRIG = new UnitInfo(9, "sprig", UnitType.COUNT, null, null);

	// Wheat flour, white, all-purpose: 1 cup = 125 g
	private static final List<Portion> FLOUR = List.of(portion(CUP, "1", "125"));
	// Butter, salted: 1 tbsp = 14.2 g, 1 cup = 227 g
	private static final List<Portion> BUTTER = List.of(portion(TBSP, "1", "14.2"), portion(CUP, "1", "227"));
	// Onions, raw
	private static final List<Portion> ONION = List.of(portion(CUP, "1", "160"), portion(LARGE, "1", "150"),
			portion(MEDIUM, "1", "110"));
	// Garlic, raw: "3 cloves" = 9 g
	private static final List<Portion> GARLIC = List.of(portion(TSP, "1", "2.8"), portion(CLOVE, "3", "9"));

	@Test
	void massUnitsUseFixedFactor() {
		assertThat(grams("200", GRAM, FLOUR)).isEqualByComparingTo("200");
		assertThat(grams("8", OUNCE, List.of())).isEqualByComparingTo("226.8");
	}

	@Test
	void volumeUsesDensityOfTheFood() {
		assertThat(grams("2", CUP, FLOUR)).isEqualByComparingTo("250");
		// 1/2 cup of flour measured in tablespoons: 8 tbsp = 62.5 g
		assertThat(grams("8", TBSP, FLOUR)).isEqualByComparingTo("62.5");
		// The cup portion (larger) is used for the density, not the tablespoon.
		assertThat(grams("1", CUP, BUTTER)).isEqualByComparingTo("227");
	}

	@Test
	void countUsesMatchingPortion() {
		assertThat(grams("1", LARGE, ONION)).isEqualByComparingTo("150");
		assertThat(grams("4", CLOVE, GARLIC)).isEqualByComparingTo("12");
	}

	@Test
	void noUnitMeansOneTypicalItem() {
		// "2 onions" -> 2 medium onions
		assertThat(grams("2", null, ONION)).isEqualByComparingTo("220");
		// "4 garlic cloves" -> the only count portion of garlic is a clove
		assertThat(grams("4", null, GARLIC)).isEqualByComparingTo("12");
	}

	@Test
	void missingSizeFallsBackToAnotherSize() {
		List<Portion> mediumOnly = List.of(portion(MEDIUM, "1", "110"));
		assertThat(grams("1", LARGE, mediumOnly)).isEqualByComparingTo("110");
	}

	@Test
	void emptyWhenWeightCannotBeKnown() {
		assertThat(GramsCalculator.grams(null, CUP, FLOUR)).isEmpty(); // "salt to taste"
		assertThat(GramsCalculator.grams(BigDecimal.TWO, SPRIG, GARLIC)).isEmpty(); // no sprig portion
		assertThat(GramsCalculator.grams(BigDecimal.ONE, CUP, List.of())).isEmpty(); // no density
	}

	private static BigDecimal grams(String quantity, UnitInfo unit, List<Portion> portions) {
		return GramsCalculator.grams(new BigDecimal(quantity), unit, portions).orElseThrow();
	}

	private static Portion portion(UnitInfo unit, String amount, String grams) {
		return new Portion(unit, new BigDecimal(amount), new BigDecimal(grams));
	}
}
