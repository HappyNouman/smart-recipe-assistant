package cz.vut.fit.recipeassistant.user;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;

import cz.vut.fit.recipeassistant.recipe.Recipe;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

/**
 * A recipe saved by a user. A user can save each recipe only once.
 */
@Entity
@Table(name = "favorites")
public class Favorite {

	@EmbeddedId
	private FavoriteId id;

	// @MapsId: the key columns are filled from these relationships.
	@MapsId("userId")
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id")
	private User user;

	@MapsId("recipeId")
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "recipe_id")
	private Recipe recipe;

	@CreationTimestamp
	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	protected Favorite() {
		// required by JPA
	}

	public Favorite(User user, Recipe recipe) {
		this.id = new FavoriteId(user.getId(), recipe.getId());
		this.user = user;
		this.recipe = recipe;
	}

	public FavoriteId getId() {
		return id;
	}

	public User getUser() {
		return user;
	}

	public Recipe getRecipe() {
		return recipe;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
