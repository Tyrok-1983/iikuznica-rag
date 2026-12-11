package ru.iikuznica.rag.config;

import lombok.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Параметры устойчивости вызова LLM (ТЗ 12.1): retry и circuit breaker.
 * Значения задаются в application.yml, правка без пересборки.
 */
@ConfigurationProperties(prefix = "rag.llm")
@Value
public class LlmProperties {

    long timeoutMs;
    int maxRetries;
    long backoffInitialMs;
    double backoffMultiplier;
    int breakerSlidingWindow;
    int breakerMinCalls;
    double breakerFailureRate;
    long breakerWaitInOpenMs;
}
