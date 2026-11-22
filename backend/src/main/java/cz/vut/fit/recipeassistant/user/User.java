package cz.vut.fit.recipeassistant.user;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * An application user with their dietary goals.
 * The table is called "users" because "user" is a reserved word in PostgreSQL.
 */
@Entity
@Table(name = "users")
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true)
	private String email;

	/** Hash of the password (never the password itself). */
	@Column(nullable = false)
	private String passwordHash;

	@Column(nullable = false, length = 100)
	private String name;

	private Integer dailyKcalGoal;

	/** e.g. "vegetarian", "vegan", "keto". */
	@Column(length = 30)
	private String dietType;

	@CreationTimestamp
	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	protected User() {
		// required by JPA
	}

	public User(String email, String passwordHash, String name) {
		this.email = email;
		this.passwordHash = passwordHash;
		this.name = name;
	}

	public Long getId() {
		return id;
	}

	public String getEmail() {
		return email;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public String getName() {
		return name;
	}

	public Integer getDailyKcalGoal() {
		return dailyKcalGoal;
	}

	public void setDailyKcalGoal(Integer dailyKcalGoal) {
		this.dailyKcalGoal = dailyKcalGoal;
	}

	public String getDietType() {
		return dietType;
	}

	public void setDietType(String dietType) {
		this.dietType = dietType;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
