package ru.iikuznica.rag.config;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Инвалидация кэша выбрана через Redis pub/sub (канал cache_invalidate) —
 * решение зафиксировано в README раздел 7.
 */
@Component
public class CachePublisher {

    public static final String CHANNEL = "cache_invalidate";

    private final StringRedisTemplate redis;

    public CachePublisher(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void invalidate(String pattern) {
        redis.convertAndSend(CHANNEL, pattern);
    }
}
