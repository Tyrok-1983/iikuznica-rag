package ru.iikuznica.rag.pipeline;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.iikuznica.rag.config.SearchProperties;
import ru.iikuznica.rag.repository.SearchRepository;
import ru.iikuznica.rag.repository.SearchRow;

import java.util.List;

/**
 * Гибридный поиск: BM25 (tsvector 'russian') + fuzzy (pg_trgm) + dense (pgvector),
 * слияние через RRF. Деградация: при недоступности dense — поиск на BM25 + fuzzy.
 */
@Service
@RequiredArgsConstructor
public class HybridSearchService {

    private final SearchRepository searchRepository;
    private final EmbeddingClient embeddingClient;
    private final CacheService cache;
    private final RrfFuser rrf;
    private final SearchProperties searchProps;
    private final VectorCodec vectorCodec;
    private final MeterRegistry registry;

    private Timer stageTimer;

    @PostConstruct
    void init() {
        stageTimer = Timer.builder("rag_stage_seconds")
                .tag("stage", "retrieve-hybrid")
                .register(registry);
    }

    @WithSpan("retrieve-hybrid")
    public List<String> search(String expandedQuery) {
        try {
            return stageTimer.recordCallable(() -> doSearch(expandedQuery));
        } catch (Exception e) {
            throw new IllegalStateException("гибридный поиск не выполнен", e);
        }
    }

    private List<String> doSearch(String expandedQuery) {
        int limit = searchProps.getCandidatesPerSource();
        List<SearchCandidate> bm25 = toCandidates(searchRepository.bm25(expandedQuery, limit));
        List<SearchCandidate> fuzzy = toCandidates(searchRepository.fuzzy(expandedQuery, limit));

        List<SearchCandidate> dense = List.of();
        try {
            float[] vec = embeddingForQuery(expandedQuery);
            dense = toCandidates(searchRepository.dense(vectorCodec.serialize(vec), limit));
        } catch (Exception e) {
            Span.current().recordException(e);
            // dense недоступен — работаем на BM25 + fuzzy
        }

        return rrf.fuse(bm25, fuzzy, dense, searchProps.getRrfK(), limit);
    }

    private List<SearchCandidate> toCandidates(List<SearchRow> rows) {
        return rows.stream()
                .map(r -> new SearchCandidate(r.getSku(), r.getScore(), 1.0))
                .toList();
    }

    /**
     * Эмбеддинг запроса с кэшированием в Redis (ключ emb:v1:{sha256}, ТЗ 7).
     */
    private float[] embeddingForQuery(String text) {
        String key = cache.embeddingKey(text);
        String cached = cache.get(key);
        if (cached != null) {
            return vectorCodec.parse(cached);
        }
        List<float[]> v = embeddingClient.embed(List.of(text));
        if (v.isEmpty()) {
            throw new IllegalStateException("пустой ответ эмбеддера");
        }
        cache.put(key, vectorCodec.serialize(v.get(0)));
        return v.get(0);
    }
}
