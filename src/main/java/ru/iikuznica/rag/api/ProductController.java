package ru.iikuznica.rag.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.iikuznica.rag.api.dto.ProductDto;
import ru.iikuznica.rag.api.mapper.ProductMapper;
import ru.iikuznica.rag.repository.ProductRepository;

/**
 * Карточки товаров каталога (ТЗ 8.1).
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Каталог", description = "Карточки товаров")
public class ProductController {

    private final ProductRepository repository;
    private final ProductMapper mapper;

    @Operation(summary = "Карточка товара по SKU")
    @ApiResponse(responseCode = "404", description = "Товар не найден")
    @GetMapping("/product/{sku}")
    public ResponseEntity<ProductDto> product(@PathVariable String sku) {
        return repository.findById(sku)
                .map(mapper::toDto)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
