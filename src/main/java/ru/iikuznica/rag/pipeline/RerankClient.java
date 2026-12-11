package ru.iikuznica.rag.pipeline;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import ru.iikuznica.rag.config.RerankProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Клиент реранкера TEI: POST /rerank, вход {query, texts, top_n},
 * выход [{index, score}]. Деградация: при ошибке вернёт null — конвейер
 * продолжит по RRF-порядку (ТЗ 12.2).
 */
@Service
@RequiredArgsConstructor
public class RerankClient {

    private final RestClient.Builder httpBuilder;
    private final ObjectMapper mapper;
    private final RerankProperties props;

    private RestClient http;

    @PostConstruct
    void init() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(props.getTimeoutMs()));
        factory.setReadTimeout(Duration.ofMillis(props.getTimeoutMs()));
        this.http = httpBuilder.baseUrl(props.getUrl()).requestFactory(factory).build();
    }

    @WithSpan("tei.rerank")
    public List<Integer> rerank(String query, List<String> texts, int topN) {
        try {
            String body = mapper.writeValueAsString(Map.of(
                    "query", query, "texts", texts, "top_n", topN));
            String response = http.post()
                    .uri("/rerank")
                    .body(body)
                    .retrieve()
                    .body(String.class);
            JsonNode arr = mapper.readTree(response);
            List<Integer> idx = new ArrayList<>();
            for (JsonNode item : arr) {
                idx.add(item.get("index").asInt());
            }
            Span.current().setAttribute("rerank.count", idx.size());
            return idx;
        } catch (Exception e) {
            Span.current().recordException(e);
            return null;
        }
    }
}
