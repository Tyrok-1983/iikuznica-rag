CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE TABLE products (
  sku         TEXT PRIMARY KEY,
  name        TEXT NOT NULL,
  category    TEXT NOT NULL,
  description TEXT NOT NULL,
  created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
  search      TSVECTOR GENERATED ALWAYS AS
              (to_tsvector('russian', coalesce(name,'') || ' ' || coalesce(description,''))) STORED
);

CREATE TABLE embeddings (
  sku        TEXT PRIMARY KEY REFERENCES products(sku) ON DELETE CASCADE,
  embedding  VECTOR(768) NOT NULL,
  model_tag  TEXT NOT NULL DEFAULT 'emb:v1',
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE synonyms (
  id        BIGSERIAL PRIMARY KEY,
  slang     TEXT NOT NULL UNIQUE,
  canonical TEXT NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE query_log (
  id          BIGSERIAL PRIMARY KEY,
  request_id  TEXT NOT NULL,
  trace_id    TEXT,
  query       TEXT NOT NULL,
  normalized  TEXT NOT NULL,
  hits        INTEGER NOT NULL,
  is_empty    BOOLEAN NOT NULL,
  used_llm    BOOLEAN NOT NULL,
  llm_latency_ms INTEGER,
  search_latency_ms INTEGER NOT NULL,
  total_latency_ms INTEGER NOT NULL,
  top_skus    TEXT[] NOT NULL,
  created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE index_jobs (
  id        UUID PRIMARY KEY,
  status    TEXT NOT NULL,
  processed INTEGER NOT NULL DEFAULT 0,
  total     INTEGER NOT NULL DEFAULT 0,
  error     TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE testset_queries (
  query_id          INTEGER PRIMARY KEY,
  query             TEXT NOT NULL,
  expected_category TEXT NOT NULL,
  type              TEXT NOT NULL
);

CREATE INDEX products_search_idx ON products USING gin (search);
CREATE INDEX products_trgm_idx   ON products USING gin ((name || ' ' || coalesce(description,'')) gin_trgm_ops);
CREATE INDEX products_category_idx ON products (category);
CREATE INDEX query_log_created_idx ON query_log (created_at);
