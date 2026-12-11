package ru.iikuznica.rag.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import ru.iikuznica.rag.admin.CatalogUploadService;
import ru.iikuznica.rag.admin.CsvProducts;
import ru.iikuznica.rag.admin.IndexRebuildService;
import ru.iikuznica.rag.pipeline.RagOrchestrator;
import ru.iikuznica.rag.pipeline.RagResult;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Сценарий live-демо (ТЗ 13.2): upload -> rebuild -> поиск находит загруженный товар.
 */
class UploadRebuildSearchTest extends IntegrationBase {

    @Autowired
    CatalogUploadService uploader;
    @Autowired
    CsvProducts csvParser;
    @Autowired
    IndexRebuildService index;
    @Autowired
    RagOrchestrator orchestrator;

    @BeforeEach
    void stubs() {
        when(embeddingClient.embed(anyList())).thenAnswer(inv -> {
            List<String> texts = inv.getArgument(0);
            return texts.stream().map(t -> hashVector(t, 768)).toList();
        });
        Mockito.when(rerankClient.rerank(anyString(), anyList(), anyInt())).thenReturn(null);
    }

    @Test
    void uploadRebuildSearch() {
        String csv = """
                sku;name;category;description
                SKU-NEW-1;Ключ рожковый уникальный Прототип;Крепёж и метизы;прототипный ключ рожковый 17 мм
                """;
        uploader.upsert(csvParser.parse(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8))));
        UUID jobId = index.startSync();
        assertEquals("DONE", index.status(jobId).getStatus().name());

        RagResult r = orchestrator.search("ключ рожковый прототип", "test-req-1");
        assertTrue(r.items().stream().anyMatch(i -> i.sku().equals("SKU-NEW-1")),
                "загруженный товар должен найтись после переиндексации");
    }
}
