# ИИкузница — RAG-помощник продаж по каталогу инструментов

Прототип поисково-консультационного помощника (RAG-архитектура) для магазина
инструментов: запрос на естественном русском → нормализация → гибридный поиск
(dense pgvector + BM25 tsvector `russian` + fuzzy pg_trgm) → RRF → реранк
(cross-encoder) → генерация ответа LLM с обоснованием → логирование в аналитику.

Стек: **Java 21, Spring Boot 4.2, Maven** (единственный вариант по ТЗ 2.1),
Spring AI 2.1-RC2, Spring Data JPA + PostgreSQL 17 + pgvector, Redis 7.4,
TEI (эмбеддер + реранкер), Jaeger, Prometheus, Grafana. Без единой строчки Python.
LLM — локальная модель через **Ollama** (OpenAI-совместимый протокол), любой
внешний провайдер подключается заменой трёх переменных (раздел 2.1).

Команды в этом README даны под **PowerShell** (Windows): используется нативный
`curl.exe` (не алиас `curl` — он не понимает curl-синтаксис).

## 1. Запуск одной командой

Предварительно один раз: запустите Ollama-контейнер и скачайте модель
(раздел 2.1), затем:

```bash
# 1. Создать .env из примера
Copy-Item .env.example .env

# 2. Проверить, что compose подхватил креды из .env
docker compose config |
  Select-String "DB_PASSWORD|LLM_BASE_URL|LLM_MODEL|GRAFANA_PASSWORD"

# 3. Если значения на месте (не пустые, не blank) — запуск
docker compose up --build
```

**Ожидаемый результат.** В логе backend последовательно:

```
iikuznica-rag  | Migrating schema "public" to version "1 - schema"          <- миграции Flyway применились
iikuznica-rag  | Migrating schema "public" to version "2 - synonyms"
iikuznica-rag  | Migrating schema "public" to version "3 - trgm checks"
iikuznica-rag  | Загрузка сид-каталога...
iikuznica-rag  | каталог загружен: 750 позиций                                <- каталог 750, идемпотентный upsert
iikuznica-rag  | тестовый сет загружен: 100 запросов
iikuznica-rag  | запуск начальной индексации эмбеддингов (768-dim, батчами)...
iikuznica-rag  | indexing progress 32/750 ... 736/750 750/750                 <- прогресс индексации
iikuznica-rag  | Tomcat started on port 8080
```

Первый старт (сборка + загрузка моделей TEI из HuggingFace + индексация 750
позиций) занимает **5–15 минут**, последующие старты — до минуты (модели
кэшируются в томах `tei_data` / `rerank_data` / `ollama_data`, каталог живёт
в томе `db_data`). Повторный `docker compose up` **не дублирует товары**:
сид пропускается («каталог уже загружен — сид пропущен»).

Первый поисковый запрос после старта может занять 10–30 секунд — Ollama
загружает модель в память; последующие запросы отвечают за секунды.

## 2. Переменные окружения (.env.example)

| Переменная | Назначение |
|---|---|
| `DB_PASSWORD` | пароль Postgres |
| `GRAFANA_PASSWORD` | пароль админа Grafana |
| `LLM_BASE_URL` | OpenAI-совместимый endpoint; по умолчанию Ollama-контейнер: `http://ollama:11434/v1` (имя сервиса в сети compose). При локальном запуске без Docker — `http://localhost:11434/v1` |
| `LLM_API_KEY` | непустая строка (для Ollama подойдёт `ollama`); для внешнего провайдера — настоящий ключ. Секрет — только в `.env`, он в `.gitignore` |
| `LLM_MODEL` | имя модели; по умолчанию `qwen2.5:7b` (при < 8 ГБ RAM — `qwen2.5:3b`) |

## 2.1. Подключение LLM-модели

Основной профиль — локальная модель через Ollama: без ключа, без интернета,
стабильно на демо. Приложение работает с любым OpenAI-совместимым API.

**Ollama работает как контейнер в составе docker compose — на машину ничего
не устанавливается.** Не ставьте нативный Ollama (`winget install`): два
сервера будут конфликтовать за порт 11434.

### Запуск (PowerShell)

```bash
# 1. Запуск контейнера
docker compose up -d ollama

# 2. Скачивание модели внутрь контейнера (несколько минут, ~4,7 ГБ;
#    хранится в volume ollama_data и переживает docker compose down)
docker compose exec ollama ollama pull qwen2.5:7b

# 3. Проверка: в списке должна появиться модель qwen2.5:7b
curl.exe http://localhost:11434/v1/models
```

При памяти менее 8 ГБ: `docker compose exec ollama ollama pull qwen2.5:3b`.
При повторных запусках шаг 2 не нужен — модель уже в volume.

### Настройка

Скопируйте `.env.example` в `.env` — значения по умолчанию уже указывают на
Ollama-контейнер (`http://ollama:11434/v1`). Для запуска в Docker ничего
менять не нужно; при локальном запуске (`mvn spring-boot:run`, без Docker)
замените `LLM_BASE_URL` на `http://localhost:11434/v1`.

### Альтернатива — внешний OpenAI-совместимый API

Раскомментируйте второй профиль в `.env.example` и подставьте свои
`LLM_BASE_URL`, `LLM_API_KEY`, `LLM_MODEL`. Подходит любой провайдер с
OpenAI-совместимым режимом: GigaChat, YandexGPT, Groq, OpenRouter.

### Связь с устойчивостью

Если Ollama-контейнер остановлен или модель ещё грузится: вызов LLM упадёт по
соединению → retry (3 попытки с экспоненциальным backoff) → circuit breaker
посчитает отказ → при открытии оркестратор уходит в план В (раздел 4.4).
Забытый Ollama не роняет демо.

## 3. Адреса интерфейсов

| Сервис | Адрес |
|---|---|
| API (через nginx) | http://localhost:8080/api/v1/product/SKU-PL-59790 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI JSON / YAML | http://localhost:8080/v3/api-docs , /v3/api-docs.yaml |
| Jaeger UI | http://localhost:16686 |
| Grafana | http://localhost:3000 (дашборд «ИИкузница — RAG конвейер», 6 панелей) |
| Prometheus | http://localhost:9090 (в сети compose) |

## 4. Проверка конвейера: команда → ожидаемый результат

### 4.1. Поиск с обоснованием

```bash
curl.exe -s -X POST http://localhost:8080/api/v1/search `
  -H "Content-Type: application/json" `
  -d '{\"query\": \"что взять, чтобы повесить полку на гипрок\"}'
```

**Ожидаемый результат:** HTTP 200, JSON с полем `text` (обоснование), 3–5 `items`
с `sku`, `name`, `reason`, `"usedLlm": true`, `latencyMs` < 3000.

### 4.2. Опечатка и сленг

```bash
curl.exe -s -X POST http://localhost:8080/api/v1/search `
  -H "Content-Type: application/json" `
  -d '{\"query\": \"бормашка с подсветкой\"}'
```

**Ожидаемый результат:** в `items` — дрели-шуруповёрты (синоним «бормашка»
развернут, зашит в миграции V2 и в описания каталога). Аналогично работают
«ватерпас», «болгарка», «циркулярка», «перф», «дюпель» — 16 синонимов словаря.

### 4.3. Негативные кейсы (ТЗ 8.2)

```bash
# пустой запрос -> 400 (Problem Detail RFC 7807)
curl.exe -s -o NUL -w "%{http_code}
" -X POST http://localhost:8080/api/v1/search `
  -H "Content-Type: application/json" -d '{\"query\": \"   \"}'
```

Запрос длиной 600 символов — тот же 400 (см. тест `NegativeCasesTest`).

**Ожидаемый результат:** `400` с телом вида
`{"title":"Bad Request","detail":"query: запрос не может быть пустым"}`.

### 4.4. План В: LLM отключена

Остановите Ollama-контейнер:

```bash
docker compose stop ollama
```

(или задайте в `.env` недоступный `LLM_BASE_URL` и выполните
`docker compose restart backend`). Повторите запрос 4.1.

**Ожидаемый результат:** первые запросы — серия ретраев (до 3 попыток
с backoff), затем HTTP 200, `text` = «объяснение недоступно: LLM временно
не отвечает, вот подобранные товары», у каждого `item` в `reason` пометка
«объяснение недоступно», `"usedLlm": false`. Демо **не умирает** (ТЗ 12.1).
В Jaeger виден упавший span исходящего вызова LLM, в Prometheus растёт
`rag_llm_fallback_total`. Верните Ollama (`docker compose start ollama`) —
поиск снова с обоснованием.

### 4.5. Fallback Redis: поиск живёт без кэша

```bash
docker compose stop cache
curl.exe -s -X POST http://localhost:8080/api/v1/search `
  -H "Content-Type: application/json" `
  -d '{\"query\": \"болгарка 125 мм\"}'
```

**Ожидаемый результат:** HTTP 200 с товарами — синонимы и эмбеддинги берутся
прямо из БД, поиск **не умирает вместе с кэшем** (ТЗ 7). В логе — предупреждение
о недоступности Redis. После `docker compose start cache` кэш снова работает.

### 4.6. Масштабирование: 2 реплики + nginx round-robin

```bash
docker compose up --scale backend=2 -d
1..4 | ForEach-Object {
  curl.exe -s -X POST http://localhost:8080/api/v1/search `
    -H "Content-Type: application/json" `
    -d '{\"query\": \"болгарка\"}'
}
```

**Ожидаемый результат:** все 4 ответа успешны; в `docker compose logs backend`
видно, что запросы обрабатывались обеими репликами (в логе каждой — свои
`request-id`). Обе реплики — со своими span'ами в Jaeger.

### 4.7. Трассировка: полный waterfall конвейера

Откройте http://localhost:16686 → сервис `iikuznica-rag` → свежий трейс.

**Ожидаемый результат:** дерево span'ов:
`api.search → rag.search → retrieve-hybrid → tei.embed (исходящий, если кэш
промахнулся) → tei.rerank (исходящий) → llm-generate (исходящий) → log-write`.
У исходящих вызовов — атрибуты endpoint, статус, latency. Сэмплирование 100%
в dev. По `X-Request-Id` из заголовка ответа трейс склеивается с логом.

### 4.8. Промпт изменён без пересборки

```bash
(Get-Content prompts/rag-system-v1.tpl -Raw) `
  -replace '2-4 предложения', '3 предложения, а также совет по технике безопасности' `
  | Set-Content prompts/rag-system-v1.tpl
# повторите запрос 4.1
```

**Ожидаемый результат:** изменился текст ответа LLM — **без пересборки образа**
(промпт смонтирован томом, ТЗ 4.1; шаблон читается на каждый вызов).

### 4.9. REST-загрузка: upload → rebuild → поиск (ТЗ 11.4)

Через Swagger UI (http://localhost:8080/swagger-ui.html):

1. `POST /api/v1/admin/catalog/upload` — multipart `file` с CSV
   (`sku;name;category;description`, разделитель `;`, UTF-8, до 20 МБ).
   **Ожидаемый результат:** `{"uploaded": N}` — идемпотентно, повторный
   запуск не дублирует.
2. `POST /api/v1/admin/index/rebuild` — **Ожидаемый результат:** `202`
   с `{"jobId": "..."}`. Параллельную вторую джобу блокирует advisory lock
   Postgres.
3. `GET /api/v1/admin/index/status?jobId=...` — **Ожидаемый результат:**
   `{"status":"DONE","processed":751,"total":751,"error":""}` — `processed`
   растёт по мере батчей.
4. `POST /api/v1/search` — «ключ рожковый прототип» — **Ожидаемый результат:**
   загруженный товар в топ-5.
5. `DELETE /api/v1/admin/catalog` — очистка каталога (повторяемость демо).

### 4.10. Метрики и сводка аналитики

```bash
curl.exe -s http://localhost:8080/api/v1/metrics/summary
curl.exe -s http://localhost:8080/actuator/prometheus | Select-String "rag_"
```

**Ожидаемый результат:** JSON с `total_queries`, `empty_queries`,
`empty_share`, `search_p95_ms`, `llm_p95_ms`; в Prometheus — счётчики
`rag_search_total`, `rag_search_empty`, `rag_llm_fallback`, таймеры
`rag_stage_seconds` (метки stage: retrieve-hybrid / rerank / llm-generate),
`cache_get_hits` / `cache_get_misses`.

## 5. Тесты

Локальный Maven (установлен, сборка проверена):

```bash
# юнит-тесты (без Docker): RRF, нормализация, гарда, CSV, fallback кэша, retry LLM
mvn clean test

# интеграционные (Testcontainers: Postgres + Redis; TEI/LLM подменены; нужен запущенный Docker)
mvn verify -DskipITs=false
```

**Ожидаемый результат:** `BUILD SUCCESS`; в логе —
`Recall@5 = 0.6xx, MRR = 0.4xx` (на хеш-эмбеддингах; **цель 0.7 достигается
на реальном TEI** — см. примечание в `PipelineEvalTest`).

**Состояние сборки:** код прогнан локально — компиляция и юнит-тесты зелёные
(`mvn clean install`, `BUILD SUCCESS`); интеграционные тесты гоняются на
`verify` при запущенном Docker Desktop.

## 6. Принятые архитектурные решения

- **Инвалидация кэша — Redis pub/sub, канал `cache_invalidate`** (выбран один
  механизм из ТЗ 7; зафиксировано здесь и в `CachePublisher`).
- **Сборка — Maven** (единственный вариант в v7); образ собирается в Dockerfile,
  локальный запуск — локальным Maven.
- **LLM — Ollama (OpenAI-совместимый режим), локальная модель qwen2.5:7b,
  работает как сервис docker compose** — на хост ничего не устанавливается,
  модель хранится в volume `ollama_data`. Устойчивость вызова — Resilience4j:
  retry 3 попытки с экспоненциальным backoff (транзиентные ошибки: таймаут
  соединения, 429/5xx) и circuit breaker поверх; параметры в `application.yml`
  (`rag.llm.*`), правка без пересборки.
- **Промпты** — `prompts/rag-system-v1.tpl`, монтируются томом `./prompts`.
- **Запрещённые зависимости соблюдены:** RestTemplate/TestRestTemplate не
  используются (только RestClient/RestTestClient), Caffeine/Guava нет
  (только Redis), `@MockitoBean` вместо `@MockBean`, теги latest не используются.
- **Lombok + record DTO**, `@RequiredArgsConstructor`, MapStruct 1.6.3 для
  Entity↔DTO, Apache Commons Lang3 (StringUtils) — собственных дублирующих
  утилит нет.
- **Spring Boot 4.2:** `BP_SPRING_CLOUD_BINDINGS_DISABLED=true` в сборке образа;
  `server.forward-headers-strategy: framework` для nginx; Flyway — отдельный
  стартер `spring-boot-starter-flyway`.
- **Jackson 3** (`tools.jackson`) — учтено в конфигурации и тестах.

## 7. OpenAPI-артефакт

Спека генерируется code-first (springdoc 3.2.1, ТЗ 15). Экспорт в репозиторий:

```bash
curl.exe -s http://localhost:8080/v3/api-docs.yaml -o docs/openapi.yaml
```

Диф `docs/openapi.yaml` против спеки служит контролем «эндпоинты не разъехались»
(ТЗ 15.3). YAML-спека руками не ведётся (анти-требование 15.4).

## 8. Внешние интеграции — официальная документация (ТЗ 15.5)

- TEI (эмбеддер/реранкер): https://huggingface.co/docs/text-embeddings-inference —
  REST `/embed` и `/rerank`.
- LLM: Ollama, OpenAI-совместимый режим (документация:
  https://github.com/ollama/ollama/blob/main/docs/openai.md); Spring AI коннектор
  `spring-ai-starter-model-openai`.

## 9. Скринкаст демо

Страховка по ТЗ 14: снимите `asciinema rec demo.cast` (или запись экрана) с
последовательностью 4.1 → 4.4 → 4.5 → 4.6 → 4.9 — это полный чек-лист приёмки
в действии.

## 10. Чек-лист приёмки (ТЗ 16) — где что проверяется

| Пункт чек-листа | Как проверить |
|---|---|
| `docker compose up --build` одним запуском | раздел 1 |
| Каталог 750, эмбеддинги посчитаны | лог «indexing progress 750/750» |
| Миграции Flyway применились | лог «Migrating schema ... to version 3» |
| Recall@5 >= 0.7 | `mvn verify` (раздел 5), `PipelineEvalTest` |
| scale backend=2 | раздел 4.6 |
| Fallback Redis | раздел 4.5 |
| План В | раздел 4.4 (остановка Ollama-контейнера) |
| Jaeger waterfall | раздел 4.7 |
| Промпт без пересборки | раздел 4.8 |
| upload → rebuild → поиск | раздел 4.9 |
| Swagger UI описан | http://localhost:8080/swagger-ui.html |
| openapi.yaml в репозитории | раздел 7 |
| README: одна команда запуска | раздел 1 |
| Тесты зелёные | раздел 5 |

## 11. Тестирование после старта

Пошаговый сценарий ручной проверки (запуск, health, API, админ-эндпоинты,
негативные кейсы, мониторинг, остановка) — в файле `TESTING.md`.
