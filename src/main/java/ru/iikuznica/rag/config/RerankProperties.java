package ru.iikuznica.rag.config;

import lombok.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Параметры клиента реранкера TEI: адрес, таймаут и глубина топа.
 */
@ConfigurationProperties(prefix = "rag.rerank")
@Value
public class RerankProperties {

    String url;
    long timeoutMs;
    int topN;
}
