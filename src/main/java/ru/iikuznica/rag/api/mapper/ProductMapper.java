package ru.iikuznica.rag.api.mapper;

import org.mapstruct.Mapper;
import ru.iikuznica.rag.api.dto.ProductDto;
import ru.iikuznica.rag.domain.Product;

/** MapStruct 1.6.3 — ручной маппинг запрещён (ТЗ 2.2). */
@Mapper(componentModel = "spring")
public interface ProductMapper {

    ProductDto toDto(Product product);
}
