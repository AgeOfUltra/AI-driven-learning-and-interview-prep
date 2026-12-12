-- Spring AI PgVectorStore table. Flyway owns it (spring.ai.vectorstore.pgvector.initialize-schema=false).
-- 384 = output size of the local all-MiniLM-L6-v2 embedding model. If you switch embedding models,
-- add a new migration that changes this size and re-index every topic.
CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS vector_store (
    id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    content   TEXT,
    metadata  JSON,
    embedding vector(384)
);

CREATE INDEX IF NOT EXISTS vector_store_embedding_idx
    ON vector_store USING HNSW (embedding vector_cosine_ops);
