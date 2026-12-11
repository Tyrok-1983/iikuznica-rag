package ru.iikuznica.rag.config;

import lombok.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Параметры клиента эмбеддера TEI: адрес, таймауты, тег модели и размер батча.
 */
@ConfigurationProperties(prefix = "rag.embedding")
@Value
public class EmbeddingProperties {

    String url;
    long timeoutMs;
    String modelTag;
    int batchSize;
}
