package ru.iikuznica.rag.admin;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import ru.iikuznica.rag.config.EmbeddingProperties;
import ru.iikuznica.rag.domain.IndexJob;
import ru.iikuznica.rag.domain.Product;
import ru.iikuznica.rag.pipeline.EmbeddingClient;
import ru.iikuznica.rag.repository.IndexJobRepository;
import ru.iikuznica.rag.repository.ProductRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

/**
 * Асинхронная переиндексация: 202 + job-id, advisory lock Postgres против
 * параллельного прогона (ТЗ 9/11.4). Прогресс пишется в index_jobs.
 * Advisory lock обязан жить на одном соединении: Spring Data берёт соединения
 * из пула по отдельности, поэтому блокировка — через raw JDBC (техническая
 * необходимость, это единственное место вне Spring Data).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IndexRebuildService {

    private static final long ADVISORY_LOCK_KEY = 918273645L;

    private final DataSource dataSource;
    private final ProductRepository products;
    private final EmbeddingClient embeddings;
    private final IndexJobRepository jobs;
    private final EmbeddingProperties embeddingProps;
    private final IndexBatchWriter batchWriter;
    private final TaskExecutor backgroundExecutor;

    public UUID start() {
        UUID jobId = createJob();
        backgroundExecutor.execute(() -> run(jobId));
        return jobId;
    }

    /**
     * Синхронный прогон для интеграционных тестов: job создаётся,
     * выполняется в вызывающем потоке.
     */
    public UUID startSync() {
        UUID jobId = createJob();
        run(jobId);
        return jobId;
    }

    public IndexJob status(UUID jobId) {
        return jobs.findById(jobId).orElseThrow();
    }

    private UUID createJob() {
        UUID jobId = UUID.randomUUID();
        jobs.save(IndexJob.builder()
                .id(jobId)
                .status(IndexJob.Status.RUNNING)
                .processed(0)
                .total((int) products.count())
                .build());
        return jobId;
    }

    void run(UUID jobId) {
        try (Connection conn = dataSource.getConnection()) {
            exec(conn, "SELECT pg_advisory_lock(" + ADVISORY_LOCK_KEY + ")");
            try {
                doIndex(jobId);
            } finally {
                exec(conn, "SELECT pg_advisory_unlock(" + ADVISORY_LOCK_KEY + ")");
            }
        } catch (Exception e) {
            fail(jobId, e);
        }
    }

    private void doIndex(UUID jobId) {
        List<Product> all = products.findAll();
        int batchSize = embeddingProps.getBatchSize();
        for (int from = 0; from < all.size(); from += batchSize) {
            int end = Math.min(from + batchSize, all.size());
            List<Product> batch = all.subList(from, end);
            List<String> texts = batch.stream()
                    .map(p -> p.getName() + " " + p.getDescription())
                    .toList();
            List<float[]> vecs = embeddings.embed(texts);
            batchWriter.writeBatch(batch, vecs, embeddingProps.getModelTag());
            markProgress(jobId, end, all.size());
        }
        markStatus(jobId, IndexJob.Status.DONE, null);
    }

    private void markProgress(UUID jobId, int processed, int total) {
        jobs.findById(jobId).ifPresent(job -> {
            job.setProcessed(processed);
            job.setTotal(total);
            jobs.save(job);
        });
        log.info("indexing progress {}/{}", processed, total);
    }

    private void markStatus(UUID jobId, IndexJob.Status status, String error) {
        jobs.findById(jobId).ifPresent(job -> {
            job.setStatus(status);
            job.setError(error);
            jobs.save(job);
        });
    }

    private void fail(UUID jobId, Exception e) {
        log.error("reindex failed", e);
        markStatus(jobId, IndexJob.Status.FAILED, truncate(e.getMessage()));
    }

    private void exec(Connection conn, String sql) throws SQLException {
        try (var st = conn.prepareStatement(sql); var rs = st.executeQuery()) {
            // результат блокировки не используется
        }
    }

    private String truncate(String msg) {
        if (msg == null) {
            return null;
        }
        return msg.length() > 2000 ? msg.substring(0, 2000) : msg;
    }
}
