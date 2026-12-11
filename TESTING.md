# Тестирование приложения после старта

Инструкция для запуска и проверки RAG-помощника. Все команды выполняются в PowerShell.

## 1. Запуск приложения

```powershell
# Сборка проекта
mvn clean install

# Запуск приложения
mvn spring-boot:run
```

Перед запуском убедитесь, что подняты инфраструктурные контейнеры (Postgres, Redis,
TEI-эмбеддер, реранкер):

```powershell
docker compose up -d
docker compose ps
```

## 2. Проверка работоспособности

Внимание: в PowerShell `curl` — это алиас к `Invoke-WebRequest`, который не поддерживает
синтаксис curl. Используйте `curl.exe` (нативный curl Windows) или `Invoke-RestMethod`.

```powershell
# Статус приложения (ожидается {"status":"UP"})
curl.exe http://localhost:8080/actuator/health

# Список доступных метрик
curl.exe http://localhost:8080/actuator/metrics
```

## 3. Тестирование API

### Поиск по каталогу (основной сценарий)

```powershell
$body = @{ query = "болгарка для гипсокартона" } | ConvertTo-Json
curl.exe -X POST http://localhost:8080/api/v1/search `
     -H "Content-Type: application/json; charset=utf-8" `
     -d $body
```

Ожидаемый ответ: JSON с полями `requestId`, `text` (обоснование), `items` (топ-5),
`usedLlm`, `latencyMs`. Если LLM недоступна — `usedLlm: false` и пометка
"объяснение недоступно" в `reason` (план В, ТЗ 12.1).

### Карточка товара по SKU

```powershell
curl.exe http://localhost:8080/api/v1/product/SKU-KR-12345
```

### Сводка бизнес-метрик за 7 дней

```powershell
curl.exe http://localhost:8080/api/v1/metrics/summary
```

### Аналитика через PowerShell (читабельный вывод)

```powershell
Invoke-RestMethod http://localhost:8080/api/v1/metrics/summary | Format-List
```

## 4. Админ-эндпоинты (ТЗ 11.4, без аутентификации)

### Загрузка каталога CSV (до 20 МБ, идемпотентный upsert по sku)

```powershell
curl.exe -X POST http://localhost:8080/api/v1/admin/catalog/upload `
     -F "file=@data/catalog_seed.csv"
```

### Запуск переиндексации (асинхронно, 202 + job-id)

```powershell
curl.exe -X POST http://localhost:8080/api/v1/admin/index/rebuild
```

### Статус переиндексации

```powershell
curl.exe "http://localhost:8080/api/v1/admin/index/status?jobId=<JOB_ID_ИЗ_ПРЕДЫДУЩЕГО_ШАГА>"
```

Поле `status` проходит состояния RUNNING -> DONE (или FAILED, тогда смотри `error`).

### Очистка каталога (для повторяемости демо и тестов)

```powershell
curl.exe -X DELETE http://localhost:8080/api/v1/admin/catalog
```

## 5. Проверка через Swagger UI

1. Откройте браузер: http://localhost:8080/swagger-ui.html
2. Проверьте доступность всех эндпоинтов и контракты (ТЗ 8.1/8.2).
3. Из Swagger можно отправлять запросы напрямую — удобно для демонстрации.

## 6. Мониторинг и логи

```powershell
# Метрики Prometheus (формат /actuator/prometheus)
curl.exe http://localhost:8080/actuator/prometheus

# Логи приложения в контейнере
docker compose logs -f backend
```

Ключевые метрики для слайда (ТЗ 8.1):
- `rag_search_total` / `rag_search_empty` / `rag_llm_fallback` — счётчики конвейера;
- `rag_stage_seconds` — таймер по стадиям (retrieve-hybrid и другие);
- `cache_get_hits` / `cache_get_misses` — попадания в кэш эмбеддингов;
- p95 search/llm — из `/api/v1/metrics/summary` или напрямую из query_log.

## 7. Негативные сценарии (проверка контракта 400)

```powershell
# Пустой запрос -> 400
curl.exe -X POST http://localhost:8080/api/v1/search `
     -H "Content-Type: application/json" `
     -d '{"query": "   "}'

# Запрос длиннее 512 символов -> 400
$long = "а" * 600
$body = @{ query = $long } | ConvertTo-Json
curl.exe -X POST http://localhost:8080/api/v1/search `
     -H "Content-Type: application/json; charset=utf-8" `
     -d $body
```

## 8. Остановка и очистка

```powershell
# Остановить приложение: Ctrl+C в консоли, где запущен mvn

# Остановить контейнеры
docker compose down

# Остановить с удалением данных (полный сброс)
docker compose down -v
```

## Типичные проблемы

| Симптом | Вероятная причина | Что делать |
|---|---|---|
| Приложение не стартует, ошибка подключения к 5432 | Postgres-контейнер не поднят | `docker compose up -d`, проверить `docker compose ps` |
| `/actuator/health` показывает DOWN на redis | Redis недоступен или Redis падал в тестах fallback | Проверить порт 6379, логи redis-контейнера |
| Поиск всегда возвращает "объяснение недоступно" | LLM недоступна / breaker открыт | Проверить `LLM_API_KEY`, лог `rag_llm_fallback`; breaker закроется через 30 с |
| Поиск ничего не находит | Каталог пуст, индексация не завершена | Проверить `/api/v1/admin/index/status`, запустить rebuild |
| Unicode-иероглифы в ответах curl | Кодировка консоли PowerShell | Выводить в файл и открывать в редакторе либо использовать Invoke-RestMethod |
