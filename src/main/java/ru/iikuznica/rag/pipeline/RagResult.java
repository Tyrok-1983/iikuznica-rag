package ru.iikuznica.rag.pipeline;

import java.util.List;

/**
 * Результат RAG-конвейера: текст ответа, позиции, признак работы LLM
 * и латентность запроса (ТЗ 8.1).
 */
public record RagResult(String requestId, String text, List<RagItem> items,
                        boolean usedLlm, long totalLatencyMs) {}
