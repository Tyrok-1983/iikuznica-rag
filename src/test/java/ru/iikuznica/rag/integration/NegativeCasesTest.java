package ru.iikuznica.rag.integration;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Негативные сценарии (ТЗ 13.2): пустой запрос, только спецсимволы, длина > лимита.
 * RestTestClient — RestTemplate запрещён (ТЗ 2.3).
 */
class NegativeCasesTest extends IntegrationBase {

    @Autowired RestTestClient rest;

    @Test
    void blankQueryIs400() {
        rest.post().uri("/api/v1/search")
                .body(Map.of("query", "   "))
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void tooLongQueryIs400() {
        String q = "а".repeat(600);
        rest.post().uri("/api/v1/search")
                .body(Map.of("query", q))
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void onlySpecialCharsIsOkEmptyItems() {
        when(embeddingClient.embed(anyList())).thenAnswer(inv -> {
            List<String> texts = inv.getArgument(0);
            return texts.stream().map(t -> hashVector(t, 768)).toList();
        });
        Mockito.when(rerankClient.rerank(anyString(), anyList(), anyInt())).thenReturn(null);
        rest.post().uri("/api/v1/search")
                .body(Map.of("query", "!!!@#$%^&*()"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.items").isEmpty();
    }
}
