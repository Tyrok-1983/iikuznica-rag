package ru.iikuznica.rag.admin;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.iikuznica.rag.domain.Product;
import ru.iikuznica.rag.repository.ProductRepository;
import ru.iikuznica.rag.repository.SearchRepository;

import java.util.List;

/**
 * Идемпотентный upsert по sku (ТЗ 11.2/11.4): повторная загрузка не дублирует
 * товары и не ломает существующие эмбеддинги. Запись — через Spring Data
 * (@Modifying-запрос в ProductRepository), транзакция на всю загрузку.
 */
@Service
@RequiredArgsConstructor
public class CatalogUploadService {

    private final ProductRepository products;
    private final SearchRepository search;

    @Transactional
    public int upsert(List<Product> items) {
        int saved = 0;
        for (Product p : items) {
            saved += products.upsert(p.getSku(), p.getName(), p.getCategory(), p.getDescription());
        }
        return saved;
    }

    @Transactional
    public int deleteAll() {
        search.deleteAllEmbeddings();
        long deleted = products.count();
        products.deleteAllInBatch();
        return (int) deleted;
    }
}
