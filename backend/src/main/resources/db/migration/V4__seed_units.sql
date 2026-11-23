-- Standard units used in recipe ingredient lines.
--
-- Volume units get a fixed size in millilitres (to_ml), so the calculator can convert
-- between them (e.g. tbsp -> cup) before using a food-specific weight from food_portions.
-- Mass units have a fixed weight in grams (to_grams). Count units ("piece", "clove")
-- have neither; their weight always comes from food_portions.
ALTER TABLE units ADD COLUMN to_ml NUMERIC(10, 4) CHECK (to_ml > 0);

ALTER TABLE units ADD CONSTRAINT ck_units_conversion CHECK (
    (type = 'MASS'   AND to_grams IS NOT NULL AND to_ml IS NULL) OR
    (type = 'VOLUME' AND to_ml IS NOT NULL AND to_grams IS NULL) OR
    (type = 'COUNT'  AND to_grams IS NULL AND to_ml IS NULL)
);

-- US customary sizes, because most recipes in the datasets are American.
INSERT INTO units (name, type, to_grams, to_ml) VALUES
    ('g',      'MASS',   1,         NULL),
    ('kg',     'MASS',   1000,      NULL),
    ('mg',     'MASS',   0.001,     NULL),
    ('oz',     'MASS',   28.3495,   NULL),
    ('lb',     'MASS',   453.5924,  NULL),

    ('ml',     'VOLUME', NULL,      1),
    ('l',      'VOLUME', NULL,      1000),
    ('pinch',  'VOLUME', NULL,      0.3081),
    ('dash',   'VOLUME', NULL,      0.6161),
    ('tsp',    'VOLUME', NULL,      4.9289),
    ('tbsp',   'VOLUME', NULL,      14.7868),
    ('fl oz',  'VOLUME', NULL,      29.5735),
    ('cup',    'VOLUME', NULL,      236.5882),
    ('pint',   'VOLUME', NULL,      473.1765),
    ('quart',  'VOLUME', NULL,      946.3529),
    ('gallon', 'VOLUME', NULL,      3785.4118),

    ('piece',   'COUNT', NULL, NULL),
    ('small',   'COUNT', NULL, NULL),
    ('medium',  'COUNT', NULL, NULL),
    ('large',   'COUNT', NULL, NULL),
    ('slice',   'COUNT', NULL, NULL),
    ('clove',   'COUNT', NULL, NULL),
    ('stick',   'COUNT', NULL, NULL),
    ('can',     'COUNT', NULL, NULL),
    ('package', 'COUNT', NULL, NULL),
    ('bunch',   'COUNT', NULL, NULL),
    ('head',    'COUNT', NULL, NULL),
    ('stalk',   'COUNT', NULL, NULL),
    ('sprig',   'COUNT', NULL, NULL);
