package ru.iikuznica.rag.admin;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;
import ru.iikuznica.rag.domain.TestsetQuery;
import ru.iikuznica.rag.repository.ProductRepository;
import ru.iikuznica.rag.repository.TestsetQueryRepository;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Сид-загрузка при старте (ТЗ 11.2): каталог из data/catalog_seed.csv
 * (classpath) и тестовый сет; идемпотентно — upsert по sku.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeedLoader implements ApplicationRunner {

    private final CatalogUploadService catalog;
    private final CsvProducts csv;
    private final ResourceLoader loader;
    private final IndexRebuildService index;
    private final ProductRepository products;
    private final TestsetQueryRepository testset;

    @Override
    public void run(ApplicationArguments args) {
        if (products.count() > 0) {
            log.info("каталог уже загружен ({} позиций) — сид пропущен", products.count());
            return;
        }
        loadCatalog();
        loadTestset();
        log.info("запуск начальной индексации эмбеддингов (батчами)...");
        index.start();
    }

    private void loadCatalog() {
        log.info("загрузка сид-каталога...");
        try (InputStream in = loader.getResource("classpath:data/catalog_seed.csv").getInputStream()) {
            int saved = catalog.upsert(csv.parse(in));
            log.info("каталог загружен: {} позиций", saved);
        } catch (IOException e) {
            throw new IllegalStateException("не удалось прочитать сид-каталог", e);
        }
    }

    private void loadTestset() {
        List<TestsetQuery> queries = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                loader.getResource("classpath:data/testset_queries.csv").getInputStream(),
                StandardCharsets.UTF_8))) {
            String header = reader.readLine();
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] p = line.split(";");
                queries.add(TestsetQuery.builder()
                        .queryId(Integer.parseInt(p[0]))
                        .query(p[1])
                        .expectedCategory(p[2])
                        .type(p[3])
                        .build());
            }
        } catch (IOException e) {
            throw new IllegalStateException("не удалось прочитать тестовый сет", e);
        }
        testset.saveAll(queries);
        log.info("тестовый сет загружен: {} запросов", queries.size());
    }
}
