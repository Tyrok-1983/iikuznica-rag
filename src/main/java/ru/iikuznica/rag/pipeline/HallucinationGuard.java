package ru.iikuznica.rag.pipeline;

import org.springframework.stereotype.Service;
import ru.iikuznica.rag.domain.Product;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Пост-проверка ответа LLM (ТЗ 12.3): SKU, названные LLM, сверяются
 * с переданным списком кандидатов; несуществующие вырезаются.
 * Юнит-тест обязателен (HallucinationGuardTest).
 */
@Service
public class HallucinationGuard {

    public List<LlmItem> filter(List<LlmItem> items, List<Product> allowed) {
        if (items == null) {
            return List.of();
        }
        Set<String> allowedSkus = allowed.stream()
                .map(Product::getSku)
                .collect(Collectors.toSet());
        return items.stream()
                .filter(i -> i != null && allowedSkus.contains(i.sku()))
                .collect(Collectors.toList());
    }
}
