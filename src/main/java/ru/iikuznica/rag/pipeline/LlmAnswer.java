package ru.iikuznica.rag.pipeline;

import java.util.List;

/**
 * Структурированный ответ LLM: текст-обоснование и список позиций.
 */
public record LlmAnswer(String text, List<LlmItem> items) {}
