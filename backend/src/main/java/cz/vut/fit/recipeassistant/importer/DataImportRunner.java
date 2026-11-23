package cz.vut.fit.recipeassistant.importer;

import java.nio.file.Path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Runs the data import when the application is started with the "import" profile:
 * <pre>
 * mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=import
 * </pre>
 * Paths to the downloaded datasets are set in application-import.properties.
 */
@Component
@Profile("import")
public class DataImportRunner implements ApplicationRunner {

	private final UsdaImporter usdaImporter;
	private final String usdaFolder;

	public DataImportRunner(UsdaImporter usdaImporter, @Value("${import.usda-folder:}") String usdaFolder) {
		this.usdaImporter = usdaImporter;
		this.usdaFolder = usdaFolder;
	}

	@Override
	public void run(ApplicationArguments args) throws Exception {
		if (!usdaFolder.isBlank()) {
			usdaImporter.importFrom(Path.of(usdaFolder));
		}
	}
}
