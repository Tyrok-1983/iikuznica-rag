-- Приведение латентностей query_log к bigint под типы сущностей (Long)
ALTER TABLE query_log ALTER COLUMN search_latency_ms TYPE bigint;
ALTER TABLE query_log ALTER COLUMN total_latency_ms TYPE bigint;
