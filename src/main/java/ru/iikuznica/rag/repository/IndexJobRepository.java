package ru.iikuznica.rag.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.iikuznica.rag.domain.IndexJob;

import java.util.UUID;

/**
 * Задания переиндексации. findById уже входит в JpaRepository —
 * метод-дубликат удалён.
 */
@Repository
public interface IndexJobRepository extends JpaRepository<IndexJob, UUID> {}
