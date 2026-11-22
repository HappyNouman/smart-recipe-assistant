package cz.vut.fit.recipeassistant.status;

import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Simple endpoint that shows the application is running and connected to the database.
 */
@RestController
@RequestMapping("/api/status")
public class StatusController {

	private final JdbcTemplate jdbcTemplate;

	public StatusController(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	@GetMapping
	public Map<String, String> status() {
		String postgresVersion = jdbcTemplate.queryForObject("SHOW server_version", String.class);
		String pgvectorVersion = jdbcTemplate.queryForObject(
				"SELECT extversion FROM pg_extension WHERE extname = 'vector'", String.class);

		return Map.of(
				"application", "recipe-assistant",
				"status", "UP",
				"postgresql", postgresVersion,
				"pgvector", pgvectorVersion);
	}
}
