package ru.iikuznica.rag.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.iikuznica.rag.domain.TestsetQuery;
import java.util.List;

@Repository
public interface TestsetQueryRepository extends JpaRepository<TestsetQuery, Integer> {

    List<TestsetQuery> findAllByOrderByQueryIdAsc();
}
