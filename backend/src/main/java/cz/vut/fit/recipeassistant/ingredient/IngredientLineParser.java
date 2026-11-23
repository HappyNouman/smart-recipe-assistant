package cz.vut.fit.recipeassistant.ingredient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Splits an ingredient line into quantity, unit and ingredient name, e.g.
 * "1 1/2 cups all-purpose flour, sifted" -> 1.5, cup, "all-purpose flour".
 * <p>
 * The unit names returned are the names in the {@code units} table. Package sizes are
 * multiplied out: "2 (15 ounce) cans black beans" -> 30, oz, "black beans".
 * This class only reads text; it does not know any foods.
 */
public final class IngredientLineParser {

	/** Result of parsing one line. Quantity and unit are null when the line has none. */
	public record ParsedLine(BigDecimal quantity, String unit, String name) {
	}

	private static final String NUMBER = "(?:\\d+\\s*-?\\s*\\d+/\\d+|\\d+/\\d+|\\d+(?:\\.\\d+)?|\\.\\d+)";

	// "12-16", "2 to 3", "1 1/2" -- but not "100% whole wheat pasta"
	private static final Pattern QUANTITY = Pattern.compile(
			"^(" + NUMBER + ")(?:\\s*(?:-|to|or)\\s*(" + NUMBER + "))?(?![\\d%/.])\\s*");

	// "(15 ounce)" or "(1 1/4 oz)" after the quantity
	private static final Pattern PACKAGE_SIZE = Pattern.compile("^\\(\\s*(" + NUMBER + ")\\s*-?\\s*([a-z. ]+?)\\s*\\)\\s*");

	// Containers whose size is given in brackets; the word itself is dropped.
	private static final Pattern CONTAINER = Pattern.compile(
			"^(?:cans?|packages?|pkgs?\\.?|packets?|cartons?|jars?|bottles?|bags?|boxe?s?|containers?|envelopes?|tubs?|tins?)\\b\\s*");

	// Our unit name for each way of writing it. Checked in order, longest forms first.
	private static final Map<Pattern, String> UNITS = new LinkedHashMap<>();

	static {
		unit("fluid ounces?|fl\\.? ?ozs?\\.?", "fl oz");
		unit("tablespoons?|tbsps?\\.?|tbls?\\.?|tbs\\.?", "tbsp");
		unit("teaspoons?|tsps?\\.?", "tsp");
		unit("cups?|c\\.", "cup");
		unit("ounces?|ozs?\\.?", "oz");
		unit("pounds?|lbs?\\.?", "lb");
		unit("kilograms?|kilos?|kgs?\\.?", "kg");
		unit("milligrams?|mg", "mg");
		unit("grams?|gr?\\.?", "g");
		unit("millilit(?:er|re)s?|mls?\\.?", "ml");
		unit("lit(?:er|re)s?|l\\.?", "l");
		unit("pinch(?:es)?", "pinch");
		unit("dash(?:es)?", "dash");
		unit("pints?|pts?\\.?", "pint");
		unit("quarts?|qts?\\.?", "quart");
		unit("gallons?|gal\\.?", "gallon");
		unit("slices?", "slice");
		unit("pieces?|pcs?\\.?", "piece");
		unit("cloves?", "clove");
		unit("sticks?", "stick");
		unit("cans?", "can");
		unit("packages?|pkgs?\\.?|packets?|envelopes?", "package");
		unit("bunch(?:es)?", "bunch");
		unit("heads?", "head");
		unit("stalks?|ribs?", "stalk");
		unit("sprigs?", "sprig");
		// Sizes: only a unit when something follows ("2 large eggs", not "1 large").
		unit("small", "small");
		unit("medium", "medium");
		unit("(?:extra[- ]large|x-large|large|jumbo)", "large");
	}

	// Words that say how the ingredient is prepared, not what it is.
	private static final Pattern PREPARATION = Pattern.compile("\\b(?:" + String.join("|", List.of(
			"chopped", "minced", "diced", "sliced", "grated", "shredded", "crushed", "peeled", "cubed", "melted",
			"softened", "beaten", "divided", "halved", "quartered", "trimmed", "rinsed", "drained", "julienned",
			"finely", "coarsely", "thinly", "roughly", "freshly", "fresh", "packed", "firmly", "lightly", "sifted",
			"optional", "about", "approximately", "heaping", "level", "scant", "good quality", "organic",
			"to taste", "for garnish", "for serving", "at room temperature", "room temperature")) + ")\\b");

	private IngredientLineParser() {
	}

	private static void unit(String regex, String unitName) {
		// The unit must be a whole word: "cups flour" matches, "cupcakes" does not.
		UNITS.put(Pattern.compile("^(?:" + regex + ")(?=[\\s,]|$)\\s*"), unitName);
	}

	public static ParsedLine parse(String line) {
		String text = normalize(line);

		BigDecimal quantity = null;
		Matcher q = QUANTITY.matcher(text);
		if (q.find()) {
			quantity = number(q.group(1));
			if (q.group(2) != null) {
				// A range: use the middle ("12-16 cups" -> 14).
				quantity = quantity.add(number(q.group(2))).divide(BigDecimal.TWO, 3, RoundingMode.HALF_UP);
			}
			text = text.substring(q.end());
		}

		String unit = null;
		Matcher size = PACKAGE_SIZE.matcher(text);
		if (quantity != null && size.find()) {
			String sizeUnit = unitAtStart(size.group(2).trim());
			if (sizeUnit != null) {
				// "2 (15 ounce) cans" -> 30 oz
				quantity = quantity.multiply(number(size.group(1)));
				unit = sizeUnit;
				text = text.substring(size.end());
				Matcher container = CONTAINER.matcher(text);
				if (container.find()) {
					text = text.substring(container.end());
				}
			}
		}

		if (unit == null) {
			for (Map.Entry<Pattern, String> rule : UNITS.entrySet()) {
				Matcher u = rule.getKey().matcher(text);
				if (u.find() && u.end() < text.length()) {
					unit = rule.getValue();
					text = text.substring(u.end());
					break;
				}
			}
		}

		return new ParsedLine(quantity == null ? null : quantity.stripTrailingZeros(), unit, cleanName(text));
	}

	/** The unit at the start of a text, e.g. "ounce" -> "oz", used for package sizes. */
	private static String unitAtStart(String text) {
		for (Map.Entry<Pattern, String> rule : UNITS.entrySet()) {
			if (rule.getKey().matcher(text).find()) {
				return rule.getValue();
			}
		}
		return null;
	}

	/** Turns what is left after quantity and unit into a name that can be looked up. */
	static String cleanName(String text) {
		String name = text
				.replaceAll("\\([^)]*\\)?", " ") // "(optional)", "(about 1/2 pound)"
				.replaceAll("\\[[^]]*]?", " ");
		int comma = name.indexOf(',');
		if (comma >= 0) {
			name = name.substring(0, comma); // "onion, chopped" -> "onion"
		}
		name = PREPARATION.matcher(name).replaceAll(" ").trim();
		// "pinto beans or black beans" -> "pinto beans"; "chopped or torn bread" -> "torn bread"
		name = name.replaceAll("^or ", "");
		int or = name.indexOf(" or ");
		if (or >= 0) {
			name = name.substring(0, or);
		}
		name = name.replaceAll("[^a-z&' -]", " ") // digits and symbols left over
				.replaceAll("\\s+-\\s+|^-|-$", " ")
				.replaceAll("\\s+", " ")
				.trim();
		return name.replaceAll("^(?:of|and|&) | (?:and|&)$", "").trim(); // "1 cup of sugar"
	}

	private static String normalize(String line) {
		String text = line.toLowerCase(Locale.ROOT)
				.replace("½", " 1/2").replace("¼", " 1/4").replace("¾", " 3/4")
				.replace("⅓", " 1/3").replace("⅔", " 2/3").replace("⅛", " 1/8")
				.replace('–', '-').replace('⁄', '/');
		// "jalapeño" -> "jalapeno"
		text = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
		return text.replaceAll("\\s+", " ").trim();
	}

	/** "1 1/2", "1-1/2", "3/4", "0.5", ".5" -> BigDecimal */
	static BigDecimal number(String text) {
		String value = text.trim();
		Matcher mixed = Pattern.compile("^(\\d+)\\s*-?\\s*(\\d+)/(\\d+)$").matcher(value);
		if (mixed.matches()) {
			return new BigDecimal(mixed.group(1)).add(fraction(mixed.group(2), mixed.group(3)));
		}
		Matcher simple = Pattern.compile("^(\\d+)/(\\d+)$").matcher(value);
		if (simple.matches()) {
			return fraction(simple.group(1), simple.group(2));
		}
		return new BigDecimal(value);
	}

	private static BigDecimal fraction(String numerator, String denominator) {
		BigDecimal d = new BigDecimal(denominator);
		if (d.signum() == 0) {
			return BigDecimal.ZERO;
		}
		return new BigDecimal(numerator).divide(d, 3, RoundingMode.HALF_UP);
	}
}
