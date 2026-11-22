package cz.vut.fit.recipeassistant.user;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Primary key of {@link Favorite}: the pair (user_id, recipe_id).
 */
@Embeddable
public class FavoriteId implements Serializable {

	@Column(name = "user_id")
	private Long userId;

	@Column(name = "recipe_id")
	private Long recipeId;

	protected FavoriteId() {
		// required by JPA
	}

	public FavoriteId(Long userId, Long recipeId) {
		this.userId = userId;
		this.recipeId = recipeId;
	}

	public Long getUserId() {
		return userId;
	}

	public Long getRecipeId() {
		return recipeId;
	}

	// A composite key must compare by value, so equals and hashCode are required.
	@Override
	public boolean equals(Object o) {
		return o instanceof FavoriteId other
				&& Objects.equals(userId, other.userId)
				&& Objects.equals(recipeId, other.recipeId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(userId, recipeId);
	}
}
