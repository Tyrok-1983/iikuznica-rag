package ru.iikuznica.rag.analytics;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.iikuznica.rag.domain.QueryLog;
import ru.iikuznica.rag.repository.AnalyticsSummaryView;
import ru.iikuznica.rag.repository.QueryLogRepository;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Запись логов запросов и сводка бизнес-метрик (ТЗ 8.1/10). Чтение и запись —
 * через Spring Data, запись — в транзакции.
 */
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final QueryLogRepository logs;

    @Transactional
    public void log(QueryLog entry) {
        logs.save(entry);
    }

    public Map<String, Object> summary() {
        AnalyticsSummaryView v = logs.summary(OffsetDateTime.now().minusDays(7));
        long total = v.getTotalQueries();
        long empty = v.getEmptyQueries();
        return Map.of(
                "total_queries", total,
                "empty_queries", empty,
                "empty_share", total == 0 ? 0.0 : (double) empty / total,
                "search_p95_ms", v.getSearchP95() == null ? 0 : v.getSearchP95(),
                "llm_p95_ms", v.getLlmP95() == null ? 0 : v.getLlmP95(),
                "llm_used", v.getLlmUsed());
    }
}
