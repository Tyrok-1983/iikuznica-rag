package ru.iikuznica.rag.pipeline;

import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Поведение retry на транзиентных ошибках LLM: юнит-тест без Spring-контекста —
 * функциональный API Resilience4j тестируется напрямую. После исчерпания
 * попыток Resilience4j пробрасывает последнюю ошибку вызывающему коду —
 * это контракт, тест проверяет и ретраи, и проброс.
 */
class LlmResilienceTest {

    private Retry retryZeroDelay() {
        return RetryRegistry.of(RetryConfig.custom()
                .maxAttempts(3)
                .waitDuration(Duration.ZERO)
                .retryExceptions(TransientLlmException.class)
                .build()).retry("llm");
    }

    @Test
    void transientErrorIsRetried() {
        AtomicInteger calls = new AtomicInteger();
        Retry retry = retryZeroDelay();

        assertThrows(TransientLlmException.class, () ->
                Retry.decorateSupplier(retry, () -> {
                    calls.incrementAndGet();
                    throw new TransientLlmException("503", null);
                }).get());

        assertEquals(3, calls.get(), "транзиентная ошибка ретраится до исчерпания попыток");
    }

    @Test
    void permanentErrorIsNotRetried() {
        AtomicInteger calls = new AtomicInteger();
        Retry retry = retryZeroDelay();

        assertThrows(IllegalArgumentException.class, () ->
                Retry.decorateSupplier(retry, () -> {
                    calls.incrementAndGet();
                    throw new IllegalArgumentException("401");
                }).get());

        assertEquals(1, calls.get(), "нетранзиентная ошибка не ретраится");
    }
}
