package ru.iikuznica.rag.pipeline;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Сериализация плотных векторов в текстовый формат pgvector "[1.0,2.0,...]"
 * и обратный разбор. Реализация на Jackson — вместо ручного парсинга строк.
 */
@Component
@RequiredArgsConstructor
public class VectorCodec {

    private final ObjectMapper mapper;

    public String serialize(float[] vector) {
        try {
            return mapper.writeValueAsString(vector);
        } catch (JacksonException e) {
            throw new IllegalStateException("не удалось сериализовать вектор", e);
        }
    }

    public float[] parse(String json) {
        try {
            return mapper.readValue(json, float[].class);
        } catch (Exception e) {
            throw new IllegalStateException("не удалось разобрать вектор: " + json, e);
        }
    }
}
