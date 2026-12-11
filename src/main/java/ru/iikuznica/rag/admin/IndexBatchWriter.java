package ru.iikuznica.rag.admin;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.iikuznica.rag.domain.Product;
import ru.iikuznica.rag.pipeline.VectorCodec;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Запись эмбеддингов батчами. Батчевый upsert оставлен на нативном JDBC:
 * Spring Data не батчит @Modifying-запросы, а переиндексация требует
 * скорости (ТЗ 9). Один батч — одна транзакция.
 */
@Component
@RequiredArgsConstructor
public class IndexBatchWriter {

    private static final String UPSERT = """
        INSERT INTO embeddings (sku, embedding, model_tag) VALUES (?, ?::vector, ?)
        ON CONFLICT (sku) DO UPDATE SET embedding = EXCLUDED.embedding,
          model_tag = EXCLUDED.model_tag, updated_at = now()
        """;

    private final JdbcTemplate jdbc;
    private final VectorCodec vectorCodec;

    @Transactional
    public int writeBatch(List<Product> batch, List<float[]> vectors, String modelTag) {
        List<Object[]> args = IntStream.range(0, batch.size())
                .mapToObj(i -> new Object[]{
                        batch.get(i).getSku(),
                        vectorCodec.serialize(vectors.get(i)),
                        modelTag})
                .toList();
        int[] result = jdbc.batchUpdate(UPSERT, args);
        return Arrays.stream(result).sum();
    }
}
