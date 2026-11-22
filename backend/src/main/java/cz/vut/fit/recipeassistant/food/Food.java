package cz.vut.fit.recipeassistant.food;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A food with its nutrient values per 100 g, imported from USDA FoodData Central or Open Food Facts.
 */
@Entity
@Table(name = "foods")
public class Food {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private String name;

	/** Dataset the food comes from, e.g. "USDA" or "OFF". */
	@Column(nullable = false, length = 20)
	private String source;

	/** ID of the food in the source dataset. */
	@Column(nullable = false, length = 50)
	private String sourceRef;

	// The default naming would give "kcal_per100g" and "carbsg", so these column names are set explicitly.
	@Column(name = "kcal_per_100g", nullable = false, precision = 8, scale = 2)
	private BigDecimal kcalPer100g;

	@Column(name = "protein_g", nullable = false, precision = 8, scale = 2)
	private BigDecimal proteinG;

	@Column(name = "carbs_g", nullable = false, precision = 8, scale = 2)
	private BigDecimal carbsG;

	@Column(name = "fat_g", nullable = false, precision = 8, scale = 2)
	private BigDecimal fatG;

	@Column(name = "fiber_g", precision = 8, scale = 2)
	private BigDecimal fiberG;

	@Column(name = "sugar_g", precision = 8, scale = 2)
	private BigDecimal sugarG;

	protected Food() {
		// required by JPA
	}

	public Food(String name, String source, String sourceRef,
			BigDecimal kcalPer100g, BigDecimal proteinG, BigDecimal carbsG, BigDecimal fatG) {
		this.name = name;
		this.source = source;
		this.sourceRef = sourceRef;
		this.kcalPer100g = kcalPer100g;
		this.proteinG = proteinG;
		this.carbsG = carbsG;
		this.fatG = fatG;
	}

	public Long getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public String getSource() {
		return source;
	}

	public String getSourceRef() {
		return sourceRef;
	}

	public BigDecimal getKcalPer100g() {
		return kcalPer100g;
	}

	public BigDecimal getProteinG() {
		return proteinG;
	}

	public BigDecimal getCarbsG() {
		return carbsG;
	}

	public BigDecimal getFatG() {
		return fatG;
	}

	public BigDecimal getFiberG() {
		return fiberG;
	}

	public void setFiberG(BigDecimal fiberG) {
		this.fiberG = fiberG;
	}

	public BigDecimal getSugarG() {
		return sugarG;
	}

	public void setSugarG(BigDecimal sugarG) {
		this.sugarG = sugarG;
	}
}
