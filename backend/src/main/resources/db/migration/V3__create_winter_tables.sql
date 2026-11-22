-- Winter semester tables. The tags table was created in V2.

-- Application users and their dietary goals.
CREATE TABLE users (
    id              BIGSERIAL PRIMARY KEY,
    email           VARCHAR(255) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    name            VARCHAR(100) NOT NULL,
    daily_kcal_goal INT CHECK (daily_kcal_goal > 0),
    diet_type       VARCHAR(30),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Units used in ingredient lines: MASS (g, kg, oz), VOLUME (ml, cup, tbsp), COUNT (piece, slice).
-- to_grams is fixed only for mass units; for volume and count it depends on the food (see food_portions).
CREATE TABLE units (
    id       BIGSERIAL PRIMARY KEY,
    name     VARCHAR(30) NOT NULL UNIQUE,
    type     VARCHAR(10) NOT NULL CHECK (type IN ('MASS', 'VOLUME', 'COUNT')),
    to_grams NUMERIC(10, 4) CHECK (to_grams > 0)
);

-- Foods with nutrient values per 100 g, imported from USDA FoodData Central or Open Food Facts.
CREATE TABLE foods (
    id            BIGSERIAL PRIMARY KEY,
    name          VARCHAR(255) NOT NULL,
    source        VARCHAR(20)  NOT NULL,  -- e.g. 'USDA', 'OFF'
    source_ref    VARCHAR(50)  NOT NULL,  -- ID of the food in the source dataset
    kcal_per_100g NUMERIC(8, 2) NOT NULL CHECK (kcal_per_100g >= 0),
    protein_g     NUMERIC(8, 2) NOT NULL CHECK (protein_g >= 0),
    carbs_g       NUMERIC(8, 2) NOT NULL CHECK (carbs_g >= 0),
    fat_g         NUMERIC(8, 2) NOT NULL CHECK (fat_g >= 0),
    fiber_g       NUMERIC(8, 2) CHECK (fiber_g >= 0),
    sugar_g       NUMERIC(8, 2) CHECK (sugar_g >= 0),
    CONSTRAINT uq_foods_source UNIQUE (source, source_ref)
);

-- Food-specific weights of non-mass units, e.g. 1 cup of cooked rice = 158 g.
CREATE TABLE food_portions (
    id      BIGSERIAL PRIMARY KEY,
    food_id BIGINT NOT NULL REFERENCES foods (id) ON DELETE CASCADE,
    unit_id BIGINT NOT NULL REFERENCES units (id),
    amount  NUMERIC(10, 3) NOT NULL CHECK (amount > 0),
    grams   NUMERIC(10, 3) NOT NULL CHECK (grams > 0)
);
CREATE INDEX ix_food_portions_food ON food_portions (food_id);

-- Recipes imported from recipe datasets (RecipeNLG, Food.com).
CREATE TABLE recipes (
    id             BIGSERIAL PRIMARY KEY,
    title          VARCHAR(255) NOT NULL,
    instructions   TEXT         NOT NULL,
    servings       INT          NOT NULL CHECK (servings > 0),
    prep_time_min  INT CHECK (prep_time_min >= 0),
    cuisine        VARCHAR(50),
    source_dataset VARCHAR(50)  NOT NULL,
    source_url     TEXT,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Many-to-many link between recipes and tags.
CREATE TABLE recipe_tags (
    recipe_id BIGINT NOT NULL REFERENCES recipes (id) ON DELETE CASCADE,
    tag_id    BIGINT NOT NULL REFERENCES tags (id) ON DELETE CASCADE,
    PRIMARY KEY (recipe_id, tag_id)
);
CREATE INDEX ix_recipe_tags_tag ON recipe_tags (tag_id);

-- One line of a recipe's ingredient list. raw_text is the original line ("2 cups flour");
-- food, unit, quantity and grams are filled in by the ingredient parser. food_id stays NULL
-- when no food was matched, and match_confidence (0-1) says how sure the match is.
CREATE TABLE recipe_ingredients (
    id               BIGSERIAL PRIMARY KEY,
    recipe_id        BIGINT NOT NULL REFERENCES recipes (id) ON DELETE CASCADE,
    food_id          BIGINT REFERENCES foods (id),
    unit_id          BIGINT REFERENCES units (id),
    quantity         NUMERIC(10, 3) CHECK (quantity > 0),
    grams            NUMERIC(10, 3) CHECK (grams >= 0),
    raw_text         TEXT NOT NULL,
    match_confidence REAL CHECK (match_confidence BETWEEN 0 AND 1)
);
CREATE INDEX ix_recipe_ingredients_recipe ON recipe_ingredients (recipe_id);
CREATE INDEX ix_recipe_ingredients_food ON recipe_ingredients (food_id);

-- Recipes a user has saved.
CREATE TABLE favorites (
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    recipe_id  BIGINT      NOT NULL REFERENCES recipes (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, recipe_id)
);
CREATE INDEX ix_favorites_recipe ON favorites (recipe_id);
