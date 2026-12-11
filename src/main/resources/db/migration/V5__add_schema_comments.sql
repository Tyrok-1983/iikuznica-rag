-- Комментарии к схеме RAG-каталога (ТЗ: документирование БД)

COMMENT ON TABLE products IS 'Каталог товаров: исходные данные для поиска и индексации';
COMMENT ON COLUMN products.sku IS 'Артикул товара, первичный ключ';
COMMENT ON COLUMN products.name IS 'Наименование товара';
COMMENT ON COLUMN products.category IS 'Категория товара (используется для фильтрации)';
COMMENT ON COLUMN products.description IS 'Текстовое описание товара';
COMMENT ON COLUMN products.created_at IS 'Момент создания записи (UTC)';
COMMENT ON COLUMN products.updated_at IS 'Момент последнего обновления записи (UTC)';
COMMENT ON COLUMN products.search IS 'Полнотекстовый индекс (tsvector, автогенерируется): name + description, конфиг russian';

COMMENT ON TABLE embeddings IS 'Эмбеддинги товаров для векторного поиска';
COMMENT ON COLUMN embeddings.sku IS 'Артикул товара, FK на products, каскадное удаление';
COMMENT ON COLUMN embeddings.embedding IS 'Вектор эмбеддинга (768 измерений, multilingual-e5-base)';
COMMENT ON COLUMN embeddings.model_tag IS 'Тег модели-кодировщика; при смене модели — сигнал к переиндексации';
COMMENT ON COLUMN embeddings.updated_at IS 'Момент последнего пересчёта эмбеддинга (UTC)';

COMMENT ON TABLE synonyms IS 'Словарь сленга: маппинг разговорных названий на канонические';
COMMENT ON COLUMN synonyms.id IS 'Суррогатный ключ';
COMMENT ON COLUMN synonyms.slang IS 'Сленговое название (уникальное)';
COMMENT ON COLUMN synonyms.canonical IS 'Каноническое название товара для подстановки в запрос';
COMMENT ON COLUMN synonyms.updated_at IS 'Момент последнего обновления маппинга (UTC)';

COMMENT ON TABLE query_log IS 'Лог поисковых запросов для метрик и тестовых наборов';
COMMENT ON COLUMN query_log.id IS 'Суррогатный ключ';
COMMENT ON COLUMN query_log.request_id IS 'Идентификатор запроса (связка с трассировкой)';
COMMENT ON COLUMN query_log.trace_id IS 'trace_id из распределённого трейсинга (Jaeger)';
COMMENT ON COLUMN query_log.query IS 'Исходный запрос пользователя';
COMMENT ON COLUMN query_log.normalized IS 'Запрос после нормализации и подстановки синонимов';
COMMENT ON COLUMN query_log.hits IS 'Количество найденных товаров';
COMMENT ON COLUMN query_log.is_empty IS 'Признак пустой выдачи';
COMMENT ON COLUMN query_log.used_llm IS 'Подключался ли LLM-fallback';
COMMENT ON COLUMN query_log.llm_latency_ms IS 'Время ответа LLM, мс (null, если LLM не использовался)';
COMMENT ON COLUMN query_log.search_latency_ms IS 'Время поискового конвейера, мс';
COMMENT ON COLUMN query_log.total_latency_ms IS 'Общее время обработки запроса, мс';
COMMENT ON COLUMN query_log.top_skus IS 'SKU из топа выдачи';
COMMENT ON COLUMN query_log.created_at IS 'Момент записи лога (UTC)';

COMMENT ON TABLE index_jobs IS 'Асинхронные задачи переиндексации каталога';
COMMENT ON COLUMN index_jobs.id IS 'Идентификатор задачи (UUID)';
COMMENT ON COLUMN index_jobs.status IS 'Статус задачи: PENDING / RUNNING / DONE / FAILED';
COMMENT ON COLUMN index_jobs.processed IS 'Обработано позиций';
COMMENT ON COLUMN index_jobs.total IS 'Всего позиций в задаче';
COMMENT ON COLUMN index_jobs.error IS 'Текст ошибки при статусе FAILED';
COMMENT ON COLUMN index_jobs.created_at IS 'Момент создания задачи (UTC)';
COMMENT ON COLUMN index_jobs.updated_at IS 'Момент последнего обновления статуса (UTC)';

COMMENT ON TABLE testset_queries IS 'Тестовый набор запросов для оценки качества поиска';
COMMENT ON COLUMN testset_queries.query_id IS 'Идентификатор тестового запроса';
COMMENT ON COLUMN testset_queries.query IS 'Тестовый запрос пользователя';
COMMENT ON COLUMN testset_queries.expected_category IS 'Ожидаемая категория в выдаче';
COMMENT ON COLUMN testset_queries.type IS 'Тип запроса (например: точное, сленг, с опечаткой)';
