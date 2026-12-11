package ru.iikuznica.rag.pipeline;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import io.micrometer.observation.annotation.Observed;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import ru.iikuznica.rag.domain.Product;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Генерация ответа LLM. Промпт читается из монтируемого каталога /app/prompts
 * (том в docker-compose), с fallback на classpath для локального запуска (ТЗ 4.1).
 * Подстановка плейсхолдеров — простая замена строк: шаблон содержит JSON-скелет
 * с фигурными скобками, которые ломают StringTemplate ("The template string is
 * not valid"), поэтому PromptTemplate не используется.
 * Структурированный вывод через ChatClient entity(LlmAnswer.class) — JSON-схема.
 * Устойчивость — Resilience4j, конфигурация в application.yml: retry внутри,
 * circuit breaker снаружи — breaker видит одну логическую операцию, а не каждую
 * попытку. Открытый breaker кидает CallNotPermittedException без сетевого
 * вызова — оркестратор уходит в план В (ТЗ 12.1).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LlmGenerator {

    /** HTTP-коды, при которых ответ LLM имеет смысл повторить. */
    private static final Set<Integer> RETRYABLE_STATUS = Set.of(429, 500, 502, 503, 504);

    private final ChatClient.Builder chatBuilder;
    private final ResourceLoader loader;
    private final RetryRegistry retryRegistry;
    private final CircuitBreakerRegistry breakerRegistry;

    private ChatClient chat;
    private Retry retry;
    private CircuitBreaker breaker;

    @PostConstruct
    void init() {
        this.chat = chatBuilder.build();
        this.retry = retryRegistry.retry("llm");
        this.breaker = breakerRegistry.circuitBreaker("llm");
    }

    @Observed(name = "rag.llm.generate")
    public LlmAnswer generate(String query, List<Product> candidates) {
        Resource prompt = promptResource();
        String candidatesBlock = candidates.stream()
                .map(p -> p.getSku() + " | " + p.getName() + " | " + p.getCategory() + " | " + p.getDescription())
                .collect(Collectors.joining("\n"));
        String rendered = render(prompt, query, candidatesBlock);

        Supplier<LlmAnswer> call = () -> {
            try {
                return chat.prompt().user(rendered).call().entity(LlmAnswer.class);
            } catch (HttpStatusCodeException e) {
                if (RETRYABLE_STATUS.contains(e.getStatusCode().value())) {
                    throw new TransientLlmException("транзиентная ошибка LLM: HTTP " + e.getStatusCode().value(), e);
                }
                throw e;
            }
        };
        return breaker.decorateSupplier(retry.decorateSupplier(call)).get();
    }

    /**
     * Рендер шаблона: читаем файл целиком и подставляем плейсхолдеры {query}
     * и {candidates} простой заменой. IOException оборачивается в unchecked —
     * ошибка чтения промпта уйдёт в план В орхестратора, не роняя запрос.
     */
    private String render(Resource prompt, String query, String candidatesBlock) {
        try {
            return prompt.getContentAsString(StandardCharsets.UTF_8)
                    .replace("{query}", query)
                    .replace("{candidates}", candidatesBlock);
        } catch (IOException e) {
            log.error("Не удалось прочитать промпт-шаблон {}", prompt, e);
            throw new IllegalStateException("ошибка чтения промпт-шаблона", e);
        }
    }

    /**
     * Промпт: в контейнере — том /app/prompts (смена без пересборки, ТЗ 4.1),
     * локально — копия из jar.
     */
    private Resource promptResource() {
        Resource prompt = loader.getResource("file:/app/prompts/rag-system-v1.tpl");
        if (!prompt.exists()) {
            prompt = loader.getResource("classpath:prompts/rag-system-v1.tpl");
        }
        return prompt;
    }
}
