package ru.iikuznica.rag.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.iikuznica.rag.domain.QueryLog;

import java.time.OffsetDateTime;

/**
 * Запись логов запросов (ТЗ 10) и аналитическая сводка за период.
 */
@Repository
public interface QueryLogRepository extends JpaRepository<QueryLog, Long> {

    @Query(value = """
        SELECT count(*)                                                       AS total_queries,
               count(*) FILTER (WHERE is_empty)                               AS empty_queries,
               percentile_disc(0.95) WITHIN GROUP (ORDER BY search_latency_ms) AS search_p95,
               percentile_disc(0.95) WITHIN GROUP (ORDER BY llm_latency_ms)
                 FILTER (WHERE llm_latency_ms IS NOT NULL)                    AS llm_p95,
               count(*) FILTER (WHERE used_llm)                               AS llm_used
        FROM query_log
        WHERE created_at > :since
        """, nativeQuery = true)
    AnalyticsSummaryView summary(@Param("since") OffsetDateTime since);
}
