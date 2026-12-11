package ru.iikuznica.rag.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.iikuznica.rag.domain.Product;

import java.util.List;

/**
 * Нативные поисковые запросы: BM25 (tsrank по tsvector 'russian'),
 * fuzzy (pg_trgm) и dense (pgvector cosine distance). Репозиторий держится
 * на сущности Product, SQL работает и по таблице embeddings (индексный
 * артефакт, доменная сущность для него не вводится).
 */
@Repository
public interface SearchRepository extends JpaRepository<Product, String> {

    @Query(value = """
        SELECT sku, ts_rank(search, websearch_to_tsquery('russian', :tsQuery)) AS score
        FROM products
        WHERE search @@ websearch_to_tsquery('russian', :tsQuery)
        ORDER BY score DESC
        LIMIT :limit
        """, nativeQuery = true)
    List<SearchRow> bm25(@Param("tsQuery") String tsQuery, @Param("limit") int limit);

    /**
     * Fuzzy-поиск через pg_trgm. ВАЖНО: оператор одиночный % (text % text),
     * %% в native-запросе Hibernate НЕ разворачивает и передаёт в Postgres
     * как есть — двойной процент не существует как оператор (SQLState 42883).
     * Параметр явно приводится к text, чтобы не зависеть от того, в каком
     * типе JDBC-драйвер биндит строку.
     */
    @Query(value = """
        SELECT sku, similarity(name || ' ' || coalesce(description, ''), cast(:text as text)) AS score
        FROM products
        WHERE (name || ' ' || coalesce(description, '')) % cast(:text as text)
        ORDER BY score DESC
        LIMIT :limit
        """, nativeQuery = true)
    List<SearchRow> fuzzy(@Param("text") String text, @Param("limit") int limit);

    @Query(value = """
        SELECT e.sku AS sku, 1 - (e.embedding <=> CAST(:vector AS vector)) AS score
        FROM embeddings e
        ORDER BY e.embedding <=> CAST(:vector AS vector)
        LIMIT :limit
        """, nativeQuery = true)
    List<SearchRow> dense(@Param("vector") String vector, @Param("limit") int limit);

    @Modifying
    @Query(value = "DELETE FROM embeddings", nativeQuery = true)
    void deleteAllEmbeddings();
}
