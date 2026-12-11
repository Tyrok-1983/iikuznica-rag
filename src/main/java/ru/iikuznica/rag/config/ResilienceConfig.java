package ru.iikuznica.rag.config;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.ResourceAccessException;
import ru.iikuznica.rag.pipeline.TransientLlmException;

import java.time.Duration;

/**
 * Реестры Resilience4j для вызова LLM. Параметры читаются из проперти файла
 * (rag.llm.*), правка конфигурации не требует пересборки.
 */
@Configuration
public class ResilienceConfig {

    /** Retry: ретраятся только транзиентные ошибки (таймаут соединения, 429/5xx). */
    @Bean
    public RetryRegistry retryRegistry(LlmProperties props) {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(props.getMaxRetries())
                .intervalFunction(IntervalFunction.ofExponentialBackoff(
                        Duration.ofMillis(props.getBackoffInitialMs()),
                        props.getBackoffMultiplier()))
                .retryExceptions(TransientLlmException.class, ResourceAccessException.class)
                .build();
        return RetryRegistry.of(config);
    }

    /** Circuit breaker: устойчивая недоступность LLM — план В оркестратора. */
    @Bean
    public CircuitBreakerRegistry circuitBreakerRegistry(LlmProperties props) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(props.getBreakerSlidingWindow())
                .minimumNumberOfCalls(props.getBreakerMinCalls())
                .failureRateThreshold((float) props.getBreakerFailureRate())
                .waitDurationInOpenState(Duration.ofMillis(props.getBreakerWaitInOpenMs()))
                .build();
        return CircuitBreakerRegistry.of(config);
    }
}
