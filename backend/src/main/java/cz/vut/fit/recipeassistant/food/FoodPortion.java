package cz.vut.fit.recipeassistant.food;

import java.math.BigDecimal;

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
 * How much a non-mass unit of a given food weighs, e.g. 1 cup of cooked rice = 158 g.
 */
@Entity
@Table(name = "food_portions")
public class FoodPortion {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "food_id")
	private Food food;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "unit_id")
	private Unit unit;

	@Column(nullable = false, precision = 10, scale = 3)
	private BigDecimal amount;

	@Column(nullable = false, precision = 10, scale = 3)
	private BigDecimal grams;

	protected FoodPortion() {
		// required by JPA
	}

	public FoodPortion(Food food, Unit unit, BigDecimal amount, BigDecimal grams) {
		this.food = food;
		this.unit = unit;
		this.amount = amount;
		this.grams = grams;
	}

	public Long getId() {
		return id;
	}

	public Food getFood() {
		return food;
	}

	public Unit getUnit() {
		return unit;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public BigDecimal getGrams() {
		return grams;
	}
}
