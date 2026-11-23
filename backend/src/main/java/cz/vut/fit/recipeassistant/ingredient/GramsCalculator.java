package cz.vut.fit.recipeassistant.ingredient;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import cz.vut.fit.recipeassistant.food.UnitType;

/**
 * Converts a quantity of a food to grams.
 * <ul>
 * <li><b>Mass</b> ("200 g", "1 lb"): fixed factor from the units table.</li>
 * <li><b>Volume</b> ("2 cups flour"): millilitres times the food's density. The density comes
 * from the food's USDA portions, e.g. 1 cup of flour = 125 g, so 1 ml = 0.528 g.</li>
 * <li><b>Count</b> ("3 cloves garlic", "2 eggs"): the USDA portion for that unit. When the line
 * has no unit ("2 eggs"), a medium portion is used, then large, piece, small, and finally any
 * count portion of the food.</li>
 * </ul>
 * Returns empty when the food has no portion that fits; the line then has no weight.
 */
public final class GramsCalculator {

	/** A unit from the units table. */
	public record UnitInfo(long id, String name, UnitType type, BigDecimal toGrams, BigDecimal toMl) {
	}

	/** A USDA portion of one food: {@code amount} of {@code unit} weighs {@code grams}. */
	public record Portion(UnitInfo unit, BigDecimal amount, BigDecimal grams) {
	}

	private static final List<String> DEFAULT_COUNT_UNITS = List.of("medium", "large", "piece", "small");

	private GramsCalculator() {
	}

	/**
	 * @param unit     null when the line has no unit ("2 eggs")
	 * @param portions the USDA portions of the matched food
	 */
	public static Optional<BigDecimal> grams(BigDecimal quantity, UnitInfo unit, List<Portion> portions) {
		if (quantity == null) {
			return Optional.empty();
		}
		BigDecimal gramsPerUnit = null;
		if (unit == null) {
			gramsPerUnit = defaultCountPortion(portions);
		}
		else if (unit.type() == UnitType.MASS) {
			gramsPerUnit = unit.toGrams();
		}
		else if (unit.type() == UnitType.VOLUME) {
			gramsPerUnit = density(portions).map(gPerMl -> gPerMl.multiply(unit.toMl())).orElse(null);
		}
		else {
			gramsPerUnit = portionFor(unit.name(), portions);
			if (gramsPerUnit == null && isSize(unit.name())) {
				// "1 large potato" when USDA only lists a medium one
				gramsPerUnit = defaultCountPortion(portions);
			}
		}
		return Optional.ofNullable(gramsPerUnit)
				.map(g -> quantity.multiply(g).setScale(1, RoundingMode.HALF_UP));
	}

	/** Grams per millilitre, from the largest volume portion (a cup is measured more exactly than a teaspoon). */
	static Optional<BigDecimal> density(List<Portion> portions) {
		return portions.stream()
				.filter(p -> p.unit().type() == UnitType.VOLUME)
				.max(Comparator.comparing(p -> p.amount().multiply(p.unit().toMl())))
				.map(p -> p.grams().divide(p.amount().multiply(p.unit().toMl()), MathContext.DECIMAL64));
	}

	private static BigDecimal defaultCountPortion(List<Portion> portions) {
		for (String name : DEFAULT_COUNT_UNITS) {
			BigDecimal grams = portionFor(name, portions);
			if (grams != null) {
				return grams;
			}
		}
		return portions.stream()
				.filter(p -> p.unit().type() == UnitType.COUNT)
				.findFirst()
				.map(GramsCalculator::gramsPerOne)
				.orElse(null);
	}

	private static BigDecimal portionFor(String unitName, List<Portion> portions) {
		return portions.stream()
				.filter(p -> p.unit().name().equals(unitName))
				.findFirst()
				.map(GramsCalculator::gramsPerOne)
				.orElse(null);
	}

	private static BigDecimal gramsPerOne(Portion p) {
		return p.grams().divide(p.amount(), MathContext.DECIMAL64);
	}

	private static boolean isSize(String unitName) {
		return unitName.equals("small") || unitName.equals("medium") || unitName.equals("large");
	}
}
