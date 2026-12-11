package ru.iikuznica.rag.api;

import io.micrometer.observation.ObservationRegistry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.iikuznica.rag.api.dto.SearchItemDto;
import ru.iikuznica.rag.api.dto.SearchRequest;
import ru.iikuznica.rag.api.dto.SearchResponse;
import ru.iikuznica.rag.pipeline.RagOrchestrator;
import ru.iikuznica.rag.pipeline.RagResult;

import java.util.UUID;

/**
 * Пользовательские эндпоинты RAG-помощника (ТЗ 8.1).
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Поиск", description = "Пользовательские эндпоинты RAG-помощника (ТЗ 8.1)")
public class SearchController {

    private final RagOrchestrator orchestrator;

    @Operation(summary = "Поиск по каталогу с обоснованием",
            description = "Принимает запрос на естественном русском языке, возвращает топ-5 товаров "
                    + "с обоснованием. При недоступности LLM возвращает топ-5 с пометкой "
                    + "'объяснение недоступно' (план В, ТЗ 12.1).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Успешный ответ",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = SearchResponse.class),
                            examples = @ExampleObject(value = """
                                    {
                                      "requestId": "f1a2b3c4-...",
                                      "text": "Для полки на гипсокартон нужны распорные дюбели...",
                                      "items": [
                                        {"sku": "SKU-KR-12345", "name": "Дюбель распорный Bosch 10 мм",
                                         "category": "Крепёж и метизы",
                                         "reason": "рассчитан на крепёж в гипсокартон, удерживает до 50 кг"}
                                      ],
                                      "usedLlm": true,
                                      "latencyMs": 940
                                    }"""))),
            @ApiResponse(responseCode = "400", description = "Некорректный запрос (пустой или длиннее 512 символов)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PostMapping(value = "/search", produces = MediaType.APPLICATION_JSON_VALUE)
    @WithSpan("api.search")
    public SearchResponse search(@Valid @RequestBody SearchRequest request,
                                 @RequestHeader(value = RequestIdFilter.HEADER, required = false) String requestId) {
        String rid = requestId != null ? requestId : UUID.randomUUID().toString();
        RagResult result = orchestrator.search(request.query(), rid);
        Span.current().setAttribute("rag.used_llm", result.usedLlm());
        return new SearchResponse(result.requestId(), result.text(),
                result.items().stream()
                        .map(i -> new SearchItemDto(i.sku(), i.name(), i.category(), i.reason()))
                        .toList(),
                result.usedLlm(), result.totalLatencyMs());
    }
}
