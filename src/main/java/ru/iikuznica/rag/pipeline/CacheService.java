package ru.iikuznica.rag.pipeline;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import ru.iikuznica.rag.config.CachePublisher;

/**
 * Кэш эмбеддингов: ключ emb:v1:{sha256(text)}, без TTL (ТЗ 7).
 * Инвалидация по готовой модели — новая версия ключа emb:v2, в текущей версии v1.
 * При недоступности Redis вызывающий код работает без кэша (fallback).
 * Хеш — библиотечный DigestUtils (commons-codec), а не ручной MessageDigest.
 */
@Service
@RequiredArgsConstructor
public class CacheService {

    private final StringRedisTemplate redis;
    private final MeterRegistry registry;

    private Counter hits;
    private Counter misses;

    @PostConstruct
    void init() {
        hits = Counter.builder("cache_get_hits").description("cache hits").register(registry);
        misses = Counter.builder("cache_get_misses").description("cache misses").register(registry);
    }

    public String embeddingKey(String text) {
        return "emb:v1:" + DigestUtils.sha256Hex(text);
    }

    public String get(String key) {
        try {
            String v = redis.opsForValue().get(key);
            if (v != null) {
                hits.increment();
            } else {
                misses.increment();
            }
            return v;
        } catch (Exception e) {
            return null;
        }
    }

    public void put(String key, String value) {
        try {
            redis.opsForValue().set(key, value);
        } catch (Exception e) {
            // кэш недоступен — не критично
        }
    }

    public void publishInvalidate(CachePublisher publisher, String key) {
        publisher.invalidate(key);
    }
}
