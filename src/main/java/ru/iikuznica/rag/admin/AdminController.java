package ru.iikuznica.rag.admin;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.iikuznica.rag.domain.IndexJob;
import ru.iikuznica.rag.domain.Product;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Админ-эндпоинты без аутентификации — решение зафиксировано в ТЗ 11.4,
 * префикс /admin — только смысловое разграничение.
 */
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@Tag(name = "Админ", description = "Загрузка каталога и переиндексация (ТЗ 11.4, без аутентификации)")
public class AdminController {

    private final CatalogUploadService catalog;
    private final IndexRebuildService index;
    private final CsvProducts csv;

    @Operation(summary = "Загрузка каталога CSV (до 20 МБ, идемпотентный upsert по sku)")
    @ApiResponse(responseCode = "200", description = "Число загруженных позиций")
    @ApiResponse(responseCode = "400", description = "Битый CSV или неверные колонки")
    @PostMapping(value = "/catalog/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadCatalog(@RequestParam("file") MultipartFile file) throws Exception {
        if (file.getSize() > 20L * 1024 * 1024) {
            throw new CsvParseException("файл больше 20 МБ");
        }
        List<Product> products = csv.parse(file.getInputStream());
        int saved = catalog.upsert(products);
        return Map.of("uploaded", saved);
    }

    @Operation(summary = "Асинхронная переиндексация: 202 + job-id")
    @ApiResponse(responseCode = "202", description = "Job-id принят в работу")
    @PostMapping("/index/rebuild")
    public ResponseEntity<Map<String, Object>> rebuild() {
        UUID jobId = index.start();
        return ResponseEntity.accepted().body(Map.of("jobId", jobId.toString()));
    }

    @Operation(summary = "Статус переиндексации: процент, счётчики, ошибка")
    @GetMapping("/index/status")
    public Map<String, Object> status(@RequestParam("jobId") String jobId) {
        IndexJob job = index.status(UUID.fromString(jobId));
        return Map.of(
                "jobId", job.getId().toString(),
                "status", job.getStatus().name(),
                "processed", job.getProcessed(),
                "total", job.getTotal(),
                "error", job.getError() == null ? "" : job.getError());
    }

    @Operation(summary = "Очистка каталога (повторяемость демо и тестов)")
    @DeleteMapping("/catalog")
    public Map<String, Object> clear() {
        return Map.of("deleted", catalog.deleteAll());
    }
}
