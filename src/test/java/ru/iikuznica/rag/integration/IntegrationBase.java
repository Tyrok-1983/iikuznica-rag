package ru.iikuznica.rag.integration;

import com.redis.testcontainers.RedisContainer;
import org.junit.jupiter.api.Tag;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import ru.iikuznica.rag.pipeline.EmbeddingClient;
import ru.iikuznica.rag.pipeline.RerankClient;

/**
 * База интеграционных тестов (ТЗ 13.2): Postgres + Redis в Testcontainers;
 * TEI-эмбеддер и реранкер подменяются Mockito-заглушками с детерминированными
 * векторами — фокус теста на конвейере и лексических сигналах, не на модели.
 */
@Tag("it")
@SpringBootTest
@ActiveProfiles("it")
public abstract class IntegrationBase {

    @MockitoBean
    protected EmbeddingClient embeddingClient;

    @MockitoBean
    protected RerankClient rerankClient;

    @MockitoBean
    protected ChatClient.Builder chatClientBuilder;

    @Autowired
    protected JdbcTemplate jdbc;

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    @ServiceConnection
    static final RedisContainer REDIS = new RedisContainer(
            DockerImageName.parse("redis:7.4-alpine"));

    static {
        POSTGRES.start();
        REDIS.start();
    }

    /** Детерминированный вектор по хешу текста — стабилен между запусками. */
    public static float[] hashVector(String text, int dim) {
        float[] v = new float[dim];
        for (int i = 0; i < dim; i++) {
            v[i] = (float) Math.sin(text.hashCode() * 0.001 * (i + 1));
        }
        return v;
    }
}
