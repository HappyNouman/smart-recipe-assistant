package cz.vut.fit.recipeassistant.recipe;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/**
 * A recipe imported from a recipe dataset, with its ingredient lines and tags.
 */
@Entity
@Table(name = "recipes")
public class Recipe {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private String title;

	@Column(nullable = false)
	private String instructions;

	@Column(nullable = false)
	private int servings;

	/** Preparation + cooking time in minutes. */
	private Integer totalTimeMin;

	@Column(length = 50)
	private String cuisine;

	/** Dataset the recipe comes from, e.g. "RecipeNLG" or "Food.com". */
	@Column(nullable = false, length = 50)
	private String sourceDataset;

	/** ID of the recipe in the source dataset, e.g. the Food.com recipe ID. */
	@Column(length = 50)
	private String sourceRef;

	private String sourceUrl;

	/** Calories per serving published by the source; used only to check our own calculation. */
	@Column(precision = 8, scale = 2)
	private BigDecimal sourceKcalPerServing;

	@CreationTimestamp
	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	// Saving or deleting a recipe also saves or deletes its ingredient lines.
	@OneToMany(mappedBy = "recipe", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<RecipeIngredient> ingredients = new ArrayList<>();

	@ManyToMany
	@JoinTable(name = "recipe_tags",
			joinColumns = @JoinColumn(name = "recipe_id"),
			inverseJoinColumns = @JoinColumn(name = "tag_id"))
	private Set<Tag> tags = new HashSet<>();

	protected Recipe() {
		// required by JPA
	}

	public Recipe(String title, String instructions, int servings, String sourceDataset) {
		this.title = title;
		this.instructions = instructions;
		this.servings = servings;
		this.sourceDataset = sourceDataset;
	}

	/** Adds an ingredient line and links it back to this recipe (both sides must be set). */
	public void addIngredient(RecipeIngredient ingredient) {
		ingredients.add(ingredient);
		ingredient.setRecipe(this);
	}

	public void addTag(Tag tag) {
		tags.add(tag);
	}

	public Long getId() {
		return id;
	}

	public String getTitle() {
		return title;
	}

	public String getInstructions() {
		return instructions;
	}

	public int getServings() {
		return servings;
	}

	public Integer getTotalTimeMin() {
		return totalTimeMin;
	}

	public void setTotalTimeMin(Integer totalTimeMin) {
		this.totalTimeMin = totalTimeMin;
	}

	public String getSourceRef() {
		return sourceRef;
	}

	public void setSourceRef(String sourceRef) {
		this.sourceRef = sourceRef;
	}

	public BigDecimal getSourceKcalPerServing() {
		return sourceKcalPerServing;
	}

	public void setSourceKcalPerServing(BigDecimal sourceKcalPerServing) {
		this.sourceKcalPerServing = sourceKcalPerServing;
	}

	public String getCuisine() {
		return cuisine;
	}

	public void setCuisine(String cuisine) {
		this.cuisine = cuisine;
	}

	public String getSourceDataset() {
		return sourceDataset;
	}

	public String getSourceUrl() {
		return sourceUrl;
	}

	public void setSourceUrl(String sourceUrl) {
		this.sourceUrl = sourceUrl;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public List<RecipeIngredient> getIngredients() {
		return Collections.unmodifiableList(ingredients);
	}

	public Set<Tag> getTags() {
		return Collections.unmodifiableSet(tags);
	}
}
