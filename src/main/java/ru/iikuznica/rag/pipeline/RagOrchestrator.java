package ru.iikuznica.rag.pipeline;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.iikuznica.rag.analytics.AnalyticsService;
import ru.iikuznica.rag.config.RerankProperties;
import ru.iikuznica.rag.config.SearchProperties;
import ru.iikuznica.rag.domain.Product;
import ru.iikuznica.rag.domain.QueryLog;
import ru.iikuznica.rag.repository.ProductRepository;

import java.time.Duration;
import java.util.List;

/**
 * Оркестратор конвейера: normalize -> retrieve-hybrid -> rrf -> rerank ->
 * llm-generate -> log-write. Каждый шаг — span + метрики Micrometer.
 * План В (ТЗ 12.1): LLM недоступна (таймаут/circuit breaker open) ->
 * топ-5 товаров с пометкой "объяснение недоступно", демо не умирает.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RagOrchestrator {

    private final QueryNormalizer normalizer;
    private final SynonymService synonyms;
    private final HybridSearchService hybrid;
    private final RerankClient rerankClient;
    private final ProductRepository products;
    private final LlmGenerator llm;
    private final HallucinationGuard guard;
    private final AnalyticsService analytics;
    private final RerankProperties rerankProps;
    private final SearchProperties searchProps;
    private final MeterRegistry registry;

    private Counter searchCounter;
    private Counter emptyCounter;
    private Counter fallbackCounter;

    @PostConstruct
    void init() {
        this.searchCounter = Counter.builder("rag_search_total").register(registry);
        this.emptyCounter = Counter.builder("rag_search_empty").register(registry);
        this.fallbackCounter = Counter.builder("rag_llm_fallback").register(registry);
    }

    @WithSpan("rag.search")
    public RagResult search(String query, String requestId) {
        long start = System.nanoTime();
        searchCounter.increment();

        String normalized = normalizer.normalize(query);
        String expanded = synonyms.expand(normalized);

        List<String> skus = hybrid.search(expanded);
        List<Product> candidates = products.findBySkuIn(skus);

        List<Product> top = reorderByRerank(expanded, candidates);

        boolean usedLlm = false;
        String text;
        List<RagItem> items;
        long llmLatency = -1L;

        if (top.isEmpty()) {
            emptyCounter.increment();
            text = "По запросу ничего не найдено. Попробуйте переформулировать запрос.";
            items = List.of();
        } else {
            items = top.stream()
                    .map(p -> new RagItem(p.getSku(), p.getName(), p.getCategory(), null))
                    .toList();
            try {
                long t0 = System.nanoTime();
                LlmAnswer answer = llm.generate(expanded, top);
                List<LlmItem> filtered = guard.filter(answer.items(), top);
                llmLatency = Duration.ofNanos(System.nanoTime() - t0).toMillis();
                text = answer.text() == null ? "" : answer.text();
                items = filtered.stream()
                        .map(fi -> {
                            Product p = top.stream()
                                    .filter(x -> x.getSku().equals(fi.sku()))
                                    .findFirst()
                                    .orElseThrow();
                            return new RagItem(p.getSku(), p.getName(), p.getCategory(), fi.reason());
                        })
                        .toList();
                usedLlm = true;
            } catch (Exception e) {
                Span.current().recordException(e);
                log.warn("LLM недоступна ({}), включается план В", e.getMessage());
                fallbackCounter.increment();
                usedLlm = false;
                text = "объяснение недоступно: LLM временно не отвечает, вот подобранные товары";
                items = top.stream()
                        .map(p -> new RagItem(p.getSku(), p.getName(), p.getCategory(),
                                "объяснение недоступно"))
                        .toList();
            }
        }

        long totalMs = Duration.ofNanos(System.nanoTime() - start).toMillis();
        Span current = Span.current();
        analytics.log(QueryLog.builder()
                .requestId(requestId)
                .traceId(current.getSpanContext().getTraceId())
                .query(query)
                .normalized(normalized)
                .hits(items.size())
                .isEmpty(items.isEmpty())
                .usedLlm(usedLlm)
                .llmLatencyMs(llmLatency < 0 ? null : llmLatency)
                .searchLatencyMs(totalMs)
                .totalLatencyMs(totalMs)
                .topSkus(items.stream().map(RagItem::sku).toArray(String[]::new))
                .build());

        return new RagResult(requestId, text, items, usedLlm, totalMs);
    }

    /**
     * Реранк с деградацией: при ошибке или пустом ответе порядок RRF сохраняется (ТЗ 12.2).
     * Лимит итоговой выдачи — rag.search.top-n (5), а не rag.rerank.top-n (размер
     * пула кандидатов для реранка).
     */
    private List<Product> reorderByRerank(String query, List<Product> candidates) {
        if (candidates.isEmpty()) {
            return List.of();
        }
        long t0 = System.nanoTime();
        try {
            List<String> texts = candidates.stream()
                    .map(p -> p.getName() + " " + p.getDescription())
                    .toList();
            List<Integer> order = rerankClient.rerank(query, texts,
                    Math.min(rerankProps.getTopN(), candidates.size()));
            if (order == null || order.isEmpty()) {
                return candidates.stream()
                        .limit(searchProps.getTopN())
                        .toList();
            }
            return order.stream()
                    .map(candidates::get)
                    .limit(searchProps.getTopN())
                    .toList();
        } catch (Exception e) {
            return candidates.stream()
                    .limit(searchProps.getTopN())
                    .toList();
        } finally {
            log.debug("rerank took {} ms", Duration.ofNanos(System.nanoTime() - t0).toMillis());
        }
    }
}
