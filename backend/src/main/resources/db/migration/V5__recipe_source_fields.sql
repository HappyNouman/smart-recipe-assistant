-- Fields needed by the recipe import.

-- Total time (preparation + cooking) is more useful for filters such as "ready in 30 minutes".
ALTER TABLE recipes RENAME COLUMN prep_time_min TO total_time_min;

-- ID of the recipe in the source dataset (e.g. the Food.com recipe ID), so the import can be
-- run again without creating duplicates.
ALTER TABLE recipes ADD COLUMN source_ref VARCHAR(50);
ALTER TABLE recipes ADD CONSTRAINT uq_recipes_source UNIQUE (source_dataset, source_ref);

-- Calories per serving as published by the source (Food.com). Kept only to compare with
-- our own calculation from USDA data; the application never shows it as its own result.
ALTER TABLE recipes ADD COLUMN source_kcal_per_serving NUMERIC(8, 2) CHECK (source_kcal_per_serving >= 0);
