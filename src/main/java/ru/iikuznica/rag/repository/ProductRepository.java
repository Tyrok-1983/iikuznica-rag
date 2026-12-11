package ru.iikuznica.rag.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.iikuznica.rag.domain.Product;

import java.util.List;
import java.util.Optional;

/**
 * Каталог товаров: чтение, поиск по списку SKU и идемпотентный upsert (ТЗ 11.2).
 */
@Repository
public interface ProductRepository extends JpaRepository<Product, String> {

    Optional<Product> findBySku(String sku);

    List<Product> findBySkuIn(List<String> skus);

    List<Product> findByCategory(String category);

    @Modifying
    @Query(value = """
        INSERT INTO products (sku, name, category, description)
        VALUES (:sku, :name, :category, :description)
        ON CONFLICT (sku) DO UPDATE SET
          name = EXCLUDED.name,
          category = EXCLUDED.category,
          description = EXCLUDED.description,
          updated_at = now()
        """, nativeQuery = true)
    int upsert(@Param("sku") String sku,
               @Param("name") String name,
               @Param("category") String category,
               @Param("description") String description);
}
