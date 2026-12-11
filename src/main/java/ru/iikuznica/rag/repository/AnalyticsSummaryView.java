package ru.iikuznica.rag.repository;

import org.springframework.stereotype.Repository;

/**
 * Проекция аналитической сводки (ТЗ 8.1, метрики для слайда).
 */
public interface AnalyticsSummaryView {

    long getTotalQueries();

    long getEmptyQueries();

    Number getSearchP95();

    Number getLlmP95();

    long getLlmUsed();
}
