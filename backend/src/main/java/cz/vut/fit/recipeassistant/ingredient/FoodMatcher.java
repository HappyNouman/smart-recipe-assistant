package cz.vut.fit.recipeassistant.ingredient;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Finds the USDA food for an ingredient name such as "unsalted butter" or "red onion".
 * <p>
 * It tries, in this order:
 * <ol>
 * <li>the name itself in the alias list ({@code ingredients/aliases.txt}), confidence 0.95;</li>
 * <li>the name without its first words, e.g. "organic whole wheat tortillas" -> "tortillas",
 * confidence 0.85 and lower for each word dropped;</li>
 * <li>a USDA food whose name contains every word of the ingredient name, preferring short
 * (generic) and raw foods, confidence 0.4-0.6.</li>
 * </ol>
 * Everything works on {@link #key(String) keys}: lower case, singular words, no punctuation.
 */
public class FoodMatcher {

	public record FoodMatch(long foodId, float confidence) {
	}

	/** A USDA food as seen by the fallback search. */
	private record Candidate(long id, Set<String> words, Set<String> firstPart, boolean raw) {
	}

	static final float ALIAS_CONFIDENCE = 0.95f;

	// Foods that should never be picked by the word search: restaurant meals, brands,
	// baby food and traditional Alaska Native foods ("Oil, spotted seal").
	private static final Pattern EXCLUDED = Pattern.compile(
			"alaska native|babyfood|infant formula|fast foods?|restaurant|school lunch|\\b[A-Z]{3,}\\b");

	// Aliases that are fine on their own ("pepper" = black pepper) but wrong as the end of a
	// longer name: "banana pepper" is not black pepper, "peanut oil" is not soybean oil.
	private static final Set<String> TOO_GENERAL_ALONE = Set.of("pepper", "oil", "cheese", "cream", "bread",
			"sauce", "juice", "chili", "vinegar", "broth", "pasta", "sausage", "beef");

	private final Map<String, Long> aliases;
	private final List<Candidate> candidates = new ArrayList<>();
	private final Map<String, Optional<FoodMatch>> searchCache = new ConcurrentHashMap<>();

	/**
	 * @param aliases ingredient key -> food ID, see {@link #readAliases}
	 * @param foods   food ID -> USDA name, for the word search
	 */
	public FoodMatcher(Map<String, Long> aliases, Map<Long, String> foods) {
		this.aliases = Map.copyOf(aliases);
		foods.forEach((id, name) -> {
			String withoutNotes = name.replaceAll("\\([^)]*\\)", " ");
			if (!EXCLUDED.matcher(withoutNotes).find() && !EXCLUDED.matcher(name.toLowerCase(Locale.ROOT)).find()) {
				Set<String> words = new LinkedHashSet<>(Arrays.asList(key(withoutNotes).split(" ")));
				// The part before the first comma says what the food is: "Beef" in "Beef, ground, raw".
				Set<String> firstPart = new HashSet<>(Arrays.asList(key(withoutNotes.split(",")[0]).split(" ")));
				candidates.add(new Candidate(id, words, firstPart, words.contains("raw")));
			}
		});
	}

	public Optional<FoodMatch> match(String ingredientName) {
		String key = key(ingredientName);
		if (key.isEmpty()) {
			return Optional.empty();
		}
		Long id = aliases.get(key);
		if (id != null) {
			return Optional.of(new FoodMatch(id, ALIAS_CONFIDENCE));
		}

		// Drop words from the front: "boneless skinless chicken thighs" -> "chicken thigh"
		String[] words = key.split(" ");
		for (int drop = 1; drop < words.length; drop++) {
			String shorter = String.join(" ", Arrays.copyOfRange(words, drop, words.length));
			if (TOO_GENERAL_ALONE.contains(shorter)) {
				continue;
			}
			id = aliases.get(shorter);
			if (id != null) {
				return Optional.of(new FoodMatch(id, Math.max(0.7f, 0.85f - 0.05f * (drop - 1))));
			}
		}

		return searchCache.computeIfAbsent(key, this::searchUsdaNames);
	}

	private Optional<FoodMatch> searchUsdaNames(String key) {
		List<String> words = List.of(key.split(" "));
		String head = words.get(words.size() - 1); // "minced beef" is beef, "oyster mushroom" is a mushroom
		if (words.stream().allMatch(w -> w.length() < 3)) {
			return Optional.empty();
		}
		Candidate best = null;
		for (Candidate c : candidates) {
			if (c.words().containsAll(words) && (best == null || isBetter(c, best, head))) {
				best = c;
			}
		}
		if (best == null) {
			return Optional.empty();
		}
		// More of the USDA name explained by the ingredient name -> more confident.
		float coverage = (float) words.size() / best.words().size();
		return Optional.of(new FoodMatch(best.id(), 0.4f + 0.2f * coverage));
	}

	private static boolean isBetter(Candidate a, Candidate b, String head) {
		boolean aNamesHead = a.firstPart().contains(head);
		if (aNamesHead != b.firstPart().contains(head)) {
			return aNamesHead; // for "beef": "Beef, ground, raw" beats "Bologna, beef"
		}
		if (a.words().size() != b.words().size()) {
			return a.words().size() < b.words().size(); // fewer extra words = more generic
		}
		return a.raw() && !b.raw();
	}

	/**
	 * Reads the alias file. Each line is {@code USDA name | alias; alias; ...}.
	 *
	 * @param foodIdsByName USDA name -> food ID
	 * @throws IllegalStateException when a USDA name in the file is not in the database,
	 *                               so a typo cannot silently drop an alias
	 */
	public static Map<String, Long> readAliases(Reader reader, Map<String, Long> foodIdsByName) throws IOException {
		Map<String, Long> aliases = new HashMap<>();
		BufferedReader lines = new BufferedReader(reader);
		String line;
		int number = 0;
		while ((line = lines.readLine()) != null) {
			number++;
			if (line.isBlank() || line.startsWith("#")) {
				continue;
			}
			String[] parts = line.split("\\|", 2);
			String usdaName = parts[0].trim();
			Long foodId = foodIdsByName.get(usdaName);
			if (foodId == null || parts.length < 2) {
				throw new IllegalStateException("aliases.txt line " + number + ": unknown USDA food '" + usdaName + "'");
			}
			for (String alias : parts[1].split(";")) {
				String key = key(alias);
				if (!key.isEmpty()) {
					Long previous = aliases.put(key, foodId);
					if (previous != null && !previous.equals(foodId)) {
						throw new IllegalStateException("aliases.txt line " + number + ": '" + alias.trim()
								+ "' is already used for another food");
					}
				}
			}
		}
		return aliases;
	}

	/** "Confectioners' Sugar" -> "confectioner sugar"; "all-purpose flour" -> "all purpose flour" */
	public static String key(String name) {
		String text = Normalizer.normalize(name.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
				.replaceAll("\\p{M}", "")
				.replace("&", " and ")
				.replaceAll("[^a-z0-9% ]", " ")
				.trim();
		if (text.isEmpty()) {
			return "";
		}
		StringBuilder key = new StringBuilder();
		for (String word : text.split("\\s+")) {
			if (!key.isEmpty()) {
				key.append(' ');
			}
			key.append(singular(word));
		}
		return key.toString();
	}

	/** A simple English singular, good enough for food words ("tomatoes", "berries", "peaches"). */
	static String singular(String word) {
		if (word.length() <= 3) {
			return word;
		}
		if (word.endsWith("ies")) {
			return word.substring(0, word.length() - 3) + "y";
		}
		if (word.endsWith("oes") || word.endsWith("ches") || word.endsWith("shes") || word.endsWith("xes")) {
			return word.substring(0, word.length() - 2);
		}
		if (word.endsWith("s") && !word.endsWith("ss") && !word.endsWith("us") && !word.endsWith("is")) {
			return word.substring(0, word.length() - 1);
		}
		return word;
	}
}
