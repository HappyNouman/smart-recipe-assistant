-- Tags describe recipes, e.g. name 'vegan' with type 'diet', or 'breakfast' with type 'meal'.
CREATE TABLE tags (
                      id   BIGSERIAL PRIMARY KEY,
                      name VARCHAR(50) NOT NULL,
                      type VARCHAR(20) NOT NULL,
                      CONSTRAINT uq_tags_name_type UNIQUE (name, type)
);