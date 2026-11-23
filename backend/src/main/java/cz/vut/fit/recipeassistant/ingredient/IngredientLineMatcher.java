package cz.vut.fit.recipeassistant.ingredient;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import cz.vut.fit.recipeassistant.ingredient.FoodMatcher.FoodMatch;
import cz.vut.fit.recipeassistant.ingredient.GramsCalculator.Portion;
import cz.vut.fit.recipeassistant.ingredient.GramsCalculator.UnitInfo;
import cz.vut.fit.recipeassistant.ingredient.IngredientLineParser.ParsedLine;

/**
 * Turns one ingredient line into quantity, unit, food and grams:
 * parse the text, find the food, then convert the quantity to grams.
 */
public class IngredientLineMatcher {

	/**
	 * @param foodId     null when no food was found
	 * @param unit       null when the line has no unit
	 * @param grams      null when the weight cannot be worked out (no quantity, or no fitting portion)
	 * @param confidence how sure the food match is, 0 when there is none
	 */
	public record MatchedLine(BigDecimal quantity, UnitInfo unit, Long foodId, BigDecimal grams, float confidence) {
	}

	// Section headings inside ingredient lists: "For the sauce:", "Topping", "Filling".
	private static final Pattern HEADING = Pattern.compile(
			"^(?:for (?:the )?.*|.*:|(?:filling|topping|crust|sauce|glaze|dressing|garnish|frosting|icing|marinade|batter|dough)s?)$");

	// Limits of the NUMERIC(10, 3) columns; larger values are parsing mistakes anyway.
	private static final BigDecimal MAX_QUANTITY = new BigDecimal("100000");
	private static final BigDecimal MAX_GRAMS = new BigDecimal("1000000");

	private final FoodMatcher foodMatcher;
	private final Map<String, UnitInfo> unitsByName;
	private final Map<Long, List<Portion>> portionsByFood;

	public IngredientLineMatcher(FoodMatcher foodMatcher, Map<String, UnitInfo> unitsByName,
			Map<Long, List<Portion>> portionsByFood) {
		this.foodMatcher = foodMatcher;
		this.unitsByName = unitsByName;
		this.portionsByFood = portionsByFood;
	}

	public MatchedLine match(String rawText) {
		ParsedLine parsed = IngredientLineParser.parse(rawText);
		BigDecimal quantity = parsed.quantity();
		if (quantity != null && (quantity.signum() <= 0 || quantity.compareTo(MAX_QUANTITY) > 0)) {
			quantity = null;
		}
		UnitInfo unit = parsed.unit() == null ? null : unitsByName.get(parsed.unit());

		if (HEADING.matcher(rawText.trim().toLowerCase()).matches()) {
			return new MatchedLine(quantity, unit, null, null, 0f);
		}
		Optional<FoodMatch> food = foodMatcher.match(parsed.name());
		if (food.isEmpty()) {
			return new MatchedLine(quantity, unit, null, null, 0f);
		}

		long foodId = food.get().foodId();
		BigDecimal grams = GramsCalculator.grams(quantity, unit, portionsByFood.getOrDefault(foodId, List.of()))
				.filter(g -> g.compareTo(MAX_GRAMS) < 0)
				.orElse(null);
		return new MatchedLine(quantity, unit, foodId, grams, food.get().confidence());
	}
}
