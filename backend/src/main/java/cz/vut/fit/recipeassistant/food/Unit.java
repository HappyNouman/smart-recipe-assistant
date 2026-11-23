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

	/** Millilitres in one unit; set only for VOLUME units (tsp = 4.9289, cup = 236.5882). */
	@Column(precision = 10, scale = 4)
	private BigDecimal toMl;

	protected Unit() {
		// required by JPA
	}

	public static Unit mass(String name, BigDecimal toGrams) {
		return new Unit(name, UnitType.MASS, toGrams, null);
	}

	public static Unit volume(String name, BigDecimal toMl) {
		return new Unit(name, UnitType.VOLUME, null, toMl);
	}

	public static Unit count(String name) {
		return new Unit(name, UnitType.COUNT, null, null);
	}

	private Unit(String name, UnitType type, BigDecimal toGrams, BigDecimal toMl) {
		this.name = name;
		this.type = type;
		this.toGrams = toGrams;
		this.toMl = toMl;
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

	public BigDecimal getToMl() {
		return toMl;
	}
}
