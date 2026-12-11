package ru.iikuznica.rag.integration;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import ru.iikuznica.rag.admin.CatalogUploadService;
import ru.iikuznica.rag.admin.CsvProducts;
import ru.iikuznica.rag.pipeline.RagOrchestrator;
import ru.iikuznica.rag.pipeline.RagResult;
import ru.iikuznica.rag.repository.ProductRepository;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Масштабирование (ТЗ 9/13.2): бэкенд stateless, состояние только в Postgres/Redis.
 * Две "реплики" (два параллельных потока) работают против общих Postgres+Redis
 * и обе обрабатывают запросы. Реальная демонстрация — docker compose --scale backend=2
 * (README раздел 6).
 */
class ScaleTwoReplicasTest extends IntegrationBase {

    @Autowired
    RagOrchestrator orchestrator;
    @Autowired
    CatalogUploadService uploader;
    @Autowired
    CsvProducts csvParser;
    @Autowired
    ProductRepository products;

    @Test
    void twoConcurrentReplicasShareState() throws Exception {
        when(embeddingClient.embed(anyList())).thenAnswer(inv -> {
            List<String> texts = inv.getArgument(0);
            return texts.stream().map(t -> hashVector(t, 768)).toList();
        });
        Mockito.when(rerankClient.rerank(anyString(), anyList(), anyInt())).thenReturn(null);

        if (products.count() == 0) {
            uploader.upsert(csvParser.parse(getClass().getResourceAsStream("/data/catalog_seed.csv")));
        }

        ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();
        Future<Boolean> f1 = pool.submit((Callable<Boolean>) () -> {
            RagResult r = orchestrator.search("болгарка", "replica-1");
            return !r.items().isEmpty();
        });
        Future<Boolean> f2 = pool.submit((Callable<Boolean>) () -> {
            RagResult r = orchestrator.search("ватерпас", "replica-2");
            return !r.items().isEmpty();
        });
        assertTrue(f1.get());
        assertTrue(f2.get());
        pool.shutdown();
    }
}
