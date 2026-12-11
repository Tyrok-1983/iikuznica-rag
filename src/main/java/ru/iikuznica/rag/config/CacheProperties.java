package ru.iikuznica.rag.config;

import lombok.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Параметры кэша: TTL словаря синонимов и TTL агрегатов (ТЗ 7).
 */
@ConfigurationProperties(prefix = "rag.cache")
@Value
public class CacheProperties {

    long synonymTtlHours;
    long aggregateTtlSeconds;
}
