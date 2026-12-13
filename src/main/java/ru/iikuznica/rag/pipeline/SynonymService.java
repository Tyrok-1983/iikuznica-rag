package ru.iikuznica.rag.pipeline;

import ru.iikuznica.rag.domain.Synonym;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import ru.iikuznica.rag.config.CacheProperties;
import ru.iikuznica.rag.config.CachePublisher;
import ru.iikuznica.rag.repository.SynonymRepository;

import java.time.Duration;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Словарь синонимов в Postgres, кэш в Redis (TTL из пропертей), fallback на БД
 * при недоступности Redis (ТЗ 7). Инвалидация — pub/sub cache_invalidate.
 */
@Service
@RequiredArgsConstructor
public class SynonymService {

    private static final String KEY = "syn:v1";

    private final SynonymRepository synonyms;
    private final StringRedisTemplate redis;
    private final CacheProperties cacheProps;
    private final ObjectMapper mapper;
    private volatile Map<String, String> dbFallback = Map.of();

    public String expand(String query) {
        Map<String, String> dict = dictionary();
        if (dict.isEmpty()) {
            return query;
        }
        String result = query;
        for (Map.Entry<String, String> e : dict.entrySet()) {
            if (result.contains(e.getKey())) {
                result = result.replace(e.getKey(), e.getKey() + " " + e.getValue());
            }
        }
        return result;
    }

    private Map<String, String> dictionary() {
        try {
            String cached = redis.opsForValue().get(KEY);
            if (cached == null) {
                Map<String, String> fresh = loadFromDb();
                redis.opsForValue().set(KEY, mapper.writeValueAsString(fresh),
                        Duration.ofHours(cacheProps.getSynonymTtlHours()));
                return fresh;
            }
            return mapper.readValue(cached, Map.class);
        } catch (Exception e) {
            // Fallback: Redis недоступен — прямой запрос в БД (ТЗ 7)
            if (dbFallback.isEmpty()) {
                dbFallback = loadFromDb();
            }
            return dbFallback;
        }
    }

    private Map<String, String> loadFromDb() {
        return synonyms.findAll().stream()
                .collect(Collectors.toMap(
                        s -> s.getSlang().toLowerCase(),
                        Synonym::getCanonical,
                        (a, b) -> a));
    }

    public void onCacheInvalidated() {
        try {
            redis.delete(KEY);
        } catch (Exception ignored) {
            // кэш недоступен — на БД
        }
    }

    public void publishInvalidate(CachePublisher publisher) {
        publisher.invalidate(KEY);
    }
}
