package cz.vut.fit.recipeassistant.recipe;

import java.math.BigDecimal;

import cz.vut.fit.recipeassistant.food.Food;
import cz.vut.fit.recipeassistant.food.Unit;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * One line of a recipe's ingredient list, e.g. "2 cups flour".
 * <p>
 * The original line is always kept in {@code rawText}. The ingredient parser fills in the
 * food, unit, quantity and grams; {@code food} stays null when no food was matched, and
 * {@code matchConfidence} (0-1) says how sure the match is.
 */
@Entity
@Table(name = "recipe_ingredients")
public class RecipeIngredient {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "recipe_id")
	private Recipe recipe;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "food_id")
	private Food food;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "unit_id")
	private Unit unit;

	@Column(precision = 10, scale = 3)
	private BigDecimal quantity;

	@Column(precision = 10, scale = 3)
	private BigDecimal grams;

	@Column(nullable = false)
	private String rawText;

	private Float matchConfidence;

	protected RecipeIngredient() {
		// required by JPA
	}

	public RecipeIngredient(String rawText) {
		this.rawText = rawText;
	}

	/** Stores the result of parsing and matching this line. */
	public void setMatch(Food food, Unit unit, BigDecimal quantity, BigDecimal grams, float matchConfidence) {
		this.food = food;
		this.unit = unit;
		this.quantity = quantity;
		this.grams = grams;
		this.matchConfidence = matchConfidence;
	}

	public Long getId() {
		return id;
	}

	public Recipe getRecipe() {
		return recipe;
	}

	// Package-private: only Recipe.addIngredient sets the recipe.
	void setRecipe(Recipe recipe) {
		this.recipe = recipe;
	}

	public Food getFood() {
		return food;
	}

	public Unit getUnit() {
		return unit;
	}

	public BigDecimal getQuantity() {
		return quantity;
	}

	public BigDecimal getGrams() {
		return grams;
	}

	public String getRawText() {
		return rawText;
	}

	public Float getMatchConfidence() {
		return matchConfidence;
	}
}
