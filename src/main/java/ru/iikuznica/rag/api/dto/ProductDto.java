package ru.iikuznica.rag.api.dto;

/** Карточка товара (ТЗ 8.1). */
public record ProductDto(String sku, String name, String category, String description) {}
