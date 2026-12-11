package ru.iikuznica.rag.api.dto;

import java.util.List;

/** Ответ поиска: топ-5 + обоснование (ТЗ 8.1). */
public record SearchResponse(
        String requestId,
        String text,
        List<SearchItemDto> items,
        boolean usedLlm,
        long latencyMs) {}
