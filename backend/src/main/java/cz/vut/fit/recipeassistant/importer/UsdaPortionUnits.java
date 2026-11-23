package cz.vut.fit.recipeassistant.importer;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Finds our unit for a USDA portion.
 * <p>
 * In SR Legacy every portion has measure_unit_id 9999 ("undetermined"); the real unit is
 * written at the start of the free-text {@code modifier}, e.g. "cup, chopped", "tbsp",
 * "large (2-1/4" dia)". Mass units (oz, lb) are skipped because their weight is fixed
 * and does not need a food portion.
 */
final class UsdaPortionUnits {

	// Checked in order, so "fl oz" is found before anything else could match.
	private static final Map<Pattern, String> RULES = new LinkedHashMap<>();

	static {
		rule("fl oz", "fl oz");
		rule("cups?", "cup");
		rule("tbsp|tablespoons?", "tbsp");
		rule("tsp|teaspoons?", "tsp");
		rule("pints?", "pint");
		rule("quarts?", "quart");
		rule("gallons?", "gallon");
		rule("slices?", "slice");
		rule("pieces?", "piece");
		rule("extra small", "small");
		rule("extra large", "large");
		// Some foods name themselves before the size: "Potato large (3" to 4-1/4" dia)".
		rule("(?:potato |onion |tomato |banana |apple |egg )?small", "small");
		rule("(?:potato |onion |tomato |banana |apple |egg )?medium", "medium");
		rule("(?:potato |onion |tomato |banana |apple |egg )?large", "large");
		// One whole item, described by what it is: "fruit (2" dia)", "pepper", "breast".
		rule("fruit|pepper|whole|each|item|unit|fillet|breast|thigh|drumstick|leg|wing|ear|link|patty"
				+ "|bulb|avocado|plum tomato|italian tomato|cherry", "piece");
		rule("cloves?", "clove");
		rule("sticks?", "stick");
		rule("cans?", "can");
		rule("packages?|pkg", "package");
		rule("bunch(es)?", "bunch");
		rule("heads?", "head");
		rule("stalks?", "stalk");
		rule("sprigs?", "sprig");
	}

	private UsdaPortionUnits() {
	}

	private static void rule(String regex, String unitName) {
		// The unit must be the first word: "cup, chopped" matches "cup", "cupcake" does not.
		RULES.put(Pattern.compile("^(" + regex + ")\\b"), unitName);
	}

	/**
	 * @return the name of one of our units, or null when the modifier has no usable unit
	 */
	static String unitNameFor(String modifier) {
		if (modifier == null) {
			return null;
		}
		String text = modifier.trim().toLowerCase(Locale.ROOT);
		for (Map.Entry<Pattern, String> rule : RULES.entrySet()) {
			if (rule.getKey().matcher(text).find()) {
				return rule.getValue();
			}
		}
		return null;
	}
}
