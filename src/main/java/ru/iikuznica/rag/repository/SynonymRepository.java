package ru.iikuznica.rag.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.iikuznica.rag.domain.Synonym;
import java.util.List;

@Repository
public interface SynonymRepository extends JpaRepository<Synonym, Long> {

    List<Synonym> findAllBy();
}
