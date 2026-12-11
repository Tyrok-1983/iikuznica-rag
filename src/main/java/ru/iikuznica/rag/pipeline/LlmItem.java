package ru.iikuznica.rag.pipeline;

/**
 * Позиция в ответе LLM: SKU и обоснование выбора.
 */
public record LlmItem(String sku, String reason) {}
