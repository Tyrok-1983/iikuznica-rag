package ru.iikuznica.rag.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "query_log")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QueryLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false)
    private String requestId;

    @Column(name = "trace_id")
    private String traceId;

    @Column(nullable = false)
    private String query;

    @Column(nullable = false)
    private String normalized;

    @Column(nullable = false)
    private int hits;

    @Column(name = "is_empty", nullable = false)
    private boolean isEmpty;

    @Column(name = "used_llm", nullable = false)
    private boolean usedLlm;

    @Column(name = "llm_latency_ms")
    private Long llmLatencyMs;

    @Column(name = "search_latency_ms", nullable = false)
    private long searchLatencyMs;

    @Column(name = "total_latency_ms", nullable = false)
    private long totalLatencyMs;

    @Column(name = "top_skus", columnDefinition = "text[]")
    private String[] topSkus;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;
}
