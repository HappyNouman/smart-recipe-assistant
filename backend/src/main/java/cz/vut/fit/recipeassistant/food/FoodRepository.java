package cz.vut.fit.recipeassistant.food;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FoodRepository extends JpaRepository<Food, Long> {

	Optional<Food> findBySourceAndSourceRef(String source, String sourceRef);
}
