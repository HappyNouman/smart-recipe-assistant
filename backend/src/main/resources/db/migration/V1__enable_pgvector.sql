-- pgvector adds the VECTOR column type used for recipe embeddings (summer semester).
-- Enabling it now checks that the database image supports it.
CREATE EXTENSION IF NOT EXISTS vector;
