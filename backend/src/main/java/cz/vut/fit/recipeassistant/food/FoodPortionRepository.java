package cz.vut.fit.recipeassistant.food;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FoodPortionRepository extends JpaRepository<FoodPortion, Long> {

	List<FoodPortion> findByFood(Food food);
}
