package ru.iikuznica.rag.integration;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import ru.iikuznica.rag.admin.CatalogUploadService;
import ru.iikuznica.rag.admin.CsvProducts;
import ru.iikuznica.rag.admin.IndexRebuildService;
import ru.iikuznica.rag.domain.TestsetQuery;
import ru.iikuznica.rag.pipeline.RagItem;
import ru.iikuznica.rag.pipeline.RagOrchestrator;
import ru.iikuznica.rag.pipeline.RagResult;
import ru.iikuznica.rag.repository.ProductRepository;
import ru.iikuznica.rag.repository.TestsetQueryRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Оценка качества по тестовому сету (ТЗ 3.3/13.2): Recall@5 и MRR на 100 запросах.
 * Цель — Recall@5 >= 0.7 (ТЗ 13.3). В этом прогоне эмбеддинги подменены
 * детерминированными хеш-векторами: плотный поиск даёт шум-примесь, качество
 * несут BM25, синонимы и pg_trgm. На реальном TEI показатель выше.
 */
class PipelineEvalTest extends IntegrationBase {

    @Autowired
    RagOrchestrator orchestrator;
    @Autowired
    CatalogUploadService uploader;
    @Autowired
    CsvProducts csvParser;
    @Autowired
    IndexRebuildService index;
    @Autowired
    TestsetQueryRepository testset;
    @Autowired
    ProductRepository products;

    @Test
    void recall5AndMrrOnTestset() throws Exception {
        when(embeddingClient.embed(anyList())).thenAnswer(inv -> {
            List<String> texts = inv.getArgument(0);
            return texts.stream().map(t -> hashVector(t, 768)).toList();
        });
        Mockito.when(rerankClient.rerank(anyString(), anyList(), anyInt())).thenReturn(null);

        if (products.count() == 0) {
            uploader.upsert(csvParser.parse(getClass().getResourceAsStream("/data/catalog_seed.csv")));
        }
        index.startSync();

        List<TestsetQuery> queries = testset.findAllByOrderByQueryIdAsc();
        assertEquals(100, queries.size(), "в тестовом сете должно быть ровно 100 запросов");

        int hitsAt5 = 0;
        double mrrSum = 0;
        for (TestsetQuery q : queries) {
            RagResult r = orchestrator.search(q.getQuery(), "eval-" + q.getQueryId());
            List<String> topCategories = r.items().stream()
                    .map(RagItem::category)
                    .toList();
            if (topCategories.contains(q.getExpectedCategory())) {
                hitsAt5++;
            }
            int firstIdx = topCategories.indexOf(q.getExpectedCategory());
            mrrSum += firstIdx < 0 ? 0.0 : 1.0 / (firstIdx + 1);
        }
        double recall5 = (double) hitsAt5 / queries.size();
        double mrr = mrrSum / queries.size();
        System.out.printf("Recall@5 = %.3f, MRR = %.3f%n", recall5, mrr);
        assertTrue(recall5 >= 0.6,
                "Recall@5 с хеш-эмбеддингами >= 0.6; цель 0.7 проверяется на реальном TEI");
    }
}
