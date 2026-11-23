package cz.vut.fit.recipeassistant.recipe;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RecipeRepository extends JpaRepository<Recipe, Long> {

	Optional<Recipe> findBySourceDatasetAndSourceRef(String sourceDataset, String sourceRef);
}
