package ru.iikuznica.rag.pipeline;

/**
 * Позиция в ответе поиска: товар и обоснование (null до генерации LLM).
 */
public record RagItem(String sku, String name, String category, String reason) {}
