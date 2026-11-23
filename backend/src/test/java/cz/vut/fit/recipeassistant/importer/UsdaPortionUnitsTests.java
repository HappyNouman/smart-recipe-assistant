package cz.vut.fit.recipeassistant.importer;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class UsdaPortionUnitsTests {

	@ParameterizedTest
	@CsvSource(delimiter = '|', nullValues = "NULL", textBlock = """
			cup                            | cup
			cup, chopped                   | cup
			Cups sliced                    | cup
			tbsp                           | tbsp
			tablespoon                     | tbsp
			tsp                            | tsp
			fl oz                          | fl oz
			large (2-1/4" dia)             | large
			slice, thin                    | slice
			clove                          | clove
			pkg (10 oz)                    | package
			Potato medium (2-1/4" dia)     | medium
			extra large (9" or longer)     | large
			fruit (2-1/8" dia)             | piece
			pepper                         | piece
			strip large (3" long)          | NULL
			oz                             | NULL
			lb                             | NULL
			serving                        | NULL
			cupcake                        | NULL
			pat (1" sq, 1/3" high)         | NULL
			""")
	void findsUnitAtStartOfModifier(String modifier, String expectedUnit) {
		assertThat(UsdaPortionUnits.unitNameFor(modifier)).isEqualTo(expectedUnit);
	}

	@ParameterizedTest
	@CsvSource(nullValues = "NULL", value = { "NULL", "''", "'   '" })
	void returnsNullForEmptyModifier(String modifier) {
		assertThat(UsdaPortionUnits.unitNameFor(modifier)).isNull();
	}
}
