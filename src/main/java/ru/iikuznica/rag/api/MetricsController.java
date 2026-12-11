package ru.iikuznica.rag.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.iikuznica.rag.analytics.AnalyticsService;

import java.util.Map;

/**
 * Сводка бизнес-метрик за 7 дней — данные для финального слайда (ТЗ 8.1).
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Аналитика", description = "Сводка бизнес-метрик (ТЗ 8.1, для слайда)")
public class MetricsController {

    private final AnalyticsService analytics;

    @Operation(summary = "Сводка аналитики за 7 дней",
            description = "Доля пустых запросов, p95 latency поиска и LLM, число запросов")
    @GetMapping("/metrics/summary")
    public Map<String, Object> summary() {
        return analytics.summary();
    }
}
