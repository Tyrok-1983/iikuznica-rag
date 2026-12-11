package ru.iikuznica.rag.api.dto;

/**
 * Позиция в ответе поиска: товар и обоснование (ТЗ 8.1).
 */
public record SearchItemDto(String sku, String name, String category, String reason) {}
