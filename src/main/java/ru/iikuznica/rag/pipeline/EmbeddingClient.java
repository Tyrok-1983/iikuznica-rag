package ru.iikuznica.rag.pipeline;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import ru.iikuznica.rag.config.EmbeddingProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Клиент TEI: POST /embed, вход {inputs: [...]}, выход [[float...]].
 * Документация: https://huggingface.co/docs/text-embeddings-inference (README 15.5).
 */
@Service
@RequiredArgsConstructor
public class EmbeddingClient {

    private final RestClient.Builder httpBuilder;
    private final ObjectMapper mapper;
    private final EmbeddingProperties props;
    private RestClient http;

    @PostConstruct
    void init() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(props.getTimeoutMs()));
        factory.setReadTimeout(Duration.ofMillis(props.getTimeoutMs()));
        this.http = httpBuilder.baseUrl(props.getUrl()).requestFactory(factory).build();
    }

    @WithSpan("tei.embed")
    public List<float[]> embed(List<String> texts) {
        try {
            String body = mapper.writeValueAsString(Map.of("inputs", texts));
            String response = http.post()
                    .uri("/embed")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);
            JsonNode arr = mapper.readTree(response);
            List<float[]> out = new ArrayList<>(arr.size());
            for (JsonNode item : arr) {
                float[] v = new float[item.size()];
                for (int i = 0; i < item.size(); i++) {
                    v[i] = (float) item.get(i).asDouble();
                }
                out.add(v);
            }
            Span.current().setAttribute("tei.count", out.size());
            return out;
        } catch (Exception e) {
            Span.current().recordException(e);
            throw new IllegalStateException("TEI embed failed", e);
        }
    }
}
