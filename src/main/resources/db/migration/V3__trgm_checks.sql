-- pg_trgm уже включён в V1; здесь проверяем готовность индекса для fuzzy-поиска
DO $$ BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_indexes WHERE indexname = 'products_trgm_idx'
  ) THEN
    RAISE EXCEPTION 'products_trgm_idx не создан';
  END IF;
END $$;
