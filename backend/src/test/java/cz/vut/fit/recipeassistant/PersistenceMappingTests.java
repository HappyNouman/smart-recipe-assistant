package cz.vut.fit.recipeassistant;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import cz.vut.fit.recipeassistant.food.Food;
import cz.vut.fit.recipeassistant.food.FoodPortion;
import cz.vut.fit.recipeassistant.food.FoodPortionRepository;
import cz.vut.fit.recipeassistant.food.FoodRepository;
import cz.vut.fit.recipeassistant.food.Unit;
import cz.vut.fit.recipeassistant.food.UnitRepository;
import cz.vut.fit.recipeassistant.food.UnitType;
import cz.vut.fit.recipeassistant.recipe.Recipe;
import cz.vut.fit.recipeassistant.recipe.RecipeIngredient;
import cz.vut.fit.recipeassistant.recipe.RecipeRepository;
import cz.vut.fit.recipeassistant.recipe.Tag;
import cz.vut.fit.recipeassistant.recipe.TagRepository;
import cz.vut.fit.recipeassistant.user.Favorite;
import cz.vut.fit.recipeassistant.user.FavoriteId;
import cz.vut.fit.recipeassistant.user.FavoriteRepository;
import cz.vut.fit.recipeassistant.user.User;
import cz.vut.fit.recipeassistant.user.UserRepository;
import jakarta.persistence.EntityManager;

/**
 * Saves and reloads every entity to check that the JPA mappings match the Flyway tables.
 * Each test runs in a transaction that is rolled back, so nothing stays in the database.
 */
@SpringBootTest
@Transactional
class PersistenceMappingTests {

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private UnitRepository unitRepository;

	@Autowired
	private FoodRepository foodRepository;

	@Autowired
	private FoodPortionRepository foodPortionRepository;

	@Autowired
	private TagRepository tagRepository;

	@Autowired
	private RecipeRepository recipeRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private FavoriteRepository favoriteRepository;

	@Test
	void savesRecipeWithIngredientsAndTags() {
		Unit gram = unitRepository.save(Unit.mass("test-g", BigDecimal.ONE));
		Unit cup = unitRepository.save(Unit.volume("test-cup", new BigDecimal("236.5882")));
		Food flour = foodRepository.save(new Food("Wheat flour", "TEST", "flour-1",
				new BigDecimal("364"), new BigDecimal("10.3"), new BigDecimal("76.3"), new BigDecimal("1.0")));
		foodPortionRepository.save(new FoodPortion(flour, cup, BigDecimal.ONE, new BigDecimal("125")));
		Tag vegan = tagRepository.save(new Tag("test-vegan", "diet"));

		Recipe recipe = new Recipe("Simple bread", "Mix and bake.", 4, "TEST");
		RecipeIngredient flourLine = new RecipeIngredient("2 cups flour");
		flourLine.setMatch(flour, cup, new BigDecimal("2"), new BigDecimal("250"), 0.95f);
		recipe.addIngredient(flourLine);
		recipe.addIngredient(new RecipeIngredient("a pinch of love"));
		recipe.addTag(vegan);
		Long recipeId = recipeRepository.save(recipe).getId();

		// Write everything to the database and forget the cached objects,
		// so the next read really comes from the tables.
		entityManager.flush();
		entityManager.clear();

		Recipe loaded = recipeRepository.findById(recipeId).orElseThrow();
		assertThat(loaded.getCreatedAt()).isNotNull();
		assertThat(loaded.getTags()).extracting(Tag::getName).containsExactly("test-vegan");
		assertThat(loaded.getIngredients()).hasSize(2);

		RecipeIngredient matched = loaded.getIngredients().get(0);
		assertThat(matched.getFood().getName()).isEqualTo("Wheat flour");
		assertThat(matched.getUnit().getType()).isEqualTo(UnitType.VOLUME);
		assertThat(matched.getGrams()).isEqualByComparingTo("250");
		assertThat(matched.getMatchConfidence()).isEqualTo(0.95f);

		RecipeIngredient unmatched = loaded.getIngredients().get(1);
		assertThat(unmatched.getFood()).isNull();
		assertThat(unmatched.getRawText()).isEqualTo("a pinch of love");

		assertThat(foodPortionRepository.findByFood(flour)).singleElement()
				.satisfies(portion -> assertThat(portion.getGrams()).isEqualByComparingTo("125"));
		assertThat(gram.getToGrams()).isEqualByComparingTo("1");
	}

	@Test
	void standardUnitsAreSeeded() {
		Unit tbsp = unitRepository.findByName("tbsp").orElseThrow();
		assertThat(tbsp.getType()).isEqualTo(UnitType.VOLUME);
		assertThat(tbsp.getToMl()).isEqualByComparingTo("14.7868");
		assertThat(tbsp.getToGrams()).isNull();

		Unit pound = unitRepository.findByName("lb").orElseThrow();
		assertThat(pound.getToGrams()).isEqualByComparingTo("453.5924");

		assertThat(unitRepository.findByName("clove").orElseThrow().getType()).isEqualTo(UnitType.COUNT);
	}

	@Test
	void savesFavoriteWithCompositeKey() {
		User user = new User("test@example.com", "not-a-real-hash", "Test User");
		user.setDailyKcalGoal(2000);
		user = userRepository.save(user);
		Recipe recipe = recipeRepository.save(new Recipe("Salad", "Chop and mix.", 2, "TEST"));
		favoriteRepository.save(new Favorite(user, recipe));

		entityManager.flush();
		entityManager.clear();

		Favorite loaded = favoriteRepository.findById(new FavoriteId(user.getId(), recipe.getId())).orElseThrow();
		assertThat(loaded.getRecipe().getTitle()).isEqualTo("Salad");
		assertThat(loaded.getUser().getDailyKcalGoal()).isEqualTo(2000);
		assertThat(loaded.getCreatedAt()).isNotNull();
	}
}
