package ru.iikuznica.rag.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** ТЗ 8.2: лимит длины запроса до 512 символов. */
public record SearchRequest(
        @NotBlank(message = "запрос не может быть пустым")
        @Size(max = 512, message = "запрос не должен превышать 512 символов")
        String query) {}
