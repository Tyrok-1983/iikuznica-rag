package ru.iikuznica.rag.pipeline;

/**
 * Кандидат поиска: SKU, скор источника и вес источника для RRF.
 */
public record SearchCandidate(String sku, double score, double weight) {}
