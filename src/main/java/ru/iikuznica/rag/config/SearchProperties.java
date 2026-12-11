package ru.iikuznica.rag.config;

import lombok.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Параметры гибридного поиска: кандидатов на источник, константа RRF и размер топа.
 */
@ConfigurationProperties(prefix = "rag.search")
@Value
public class SearchProperties {

    int candidatesPerSource;
    int rrfK;
    int topN;
}
