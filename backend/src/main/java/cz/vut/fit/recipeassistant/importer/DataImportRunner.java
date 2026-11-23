package cz.vut.fit.recipeassistant.importer;

import java.nio.file.Path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import cz.vut.fit.recipeassistant.ingredient.IngredientMatchingService;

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
	private final RecipeImporter recipeImporter;
	private final IngredientMatchingService ingredientMatching;
	private final String usdaFolder;
	private final String foodComFile;
	private final String recipeNlgFile;
	private final int recipesLimit;
	private final boolean matchIngredients;

	public DataImportRunner(UsdaImporter usdaImporter, RecipeImporter recipeImporter,
			IngredientMatchingService ingredientMatching,
			@Value("${import.usda-folder:}") String usdaFolder,
			@Value("${import.foodcom-file:}") String foodComFile,
			@Value("${import.recipenlg-file:}") String recipeNlgFile,
			@Value("${import.recipes-limit:10000}") int recipesLimit,
			@Value("${import.match-ingredients:true}") boolean matchIngredients) {
		this.usdaImporter = usdaImporter;
		this.recipeImporter = recipeImporter;
		this.ingredientMatching = ingredientMatching;
		this.usdaFolder = usdaFolder;
		this.foodComFile = foodComFile;
		this.recipeNlgFile = recipeNlgFile;
		this.recipesLimit = recipesLimit;
		this.matchIngredients = matchIngredients;
	}

	@Override
	public void run(ApplicationArguments args) throws Exception {
		if (!usdaFolder.isBlank()) {
			usdaImporter.importFrom(Path.of(usdaFolder));
		}
		if (!foodComFile.isBlank() && !recipeNlgFile.isBlank()) {
			recipeImporter.importFrom(Path.of(foodComFile), Path.of(recipeNlgFile), recipesLimit);
		}
		if (matchIngredients) {
			ingredientMatching.matchAll();
		}
	}
}
