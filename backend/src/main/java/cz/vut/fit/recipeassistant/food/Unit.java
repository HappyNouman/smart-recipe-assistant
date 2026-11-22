package cz.vut.fit.recipeassistant.food;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A unit used in ingredient lines, e.g. "g", "cup" or "piece".
 */
@Entity
@Table(name = "units")
public class Unit {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true, length = 30)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private UnitType type;

	/** Grams in one unit; set only for MASS units (g = 1, kg = 1000, oz = 28.3495). */
	@Column(precision = 10, scale = 4)
	private BigDecimal toGrams;

	protected Unit() {
		// required by JPA
	}

	public Unit(String name, UnitType type, BigDecimal toGrams) {
		this.name = name;
		this.type = type;
		this.toGrams = toGrams;
	}

	public Long getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public UnitType getType() {
		return type;
	}

	public BigDecimal getToGrams() {
		return toGrams;
	}
}
