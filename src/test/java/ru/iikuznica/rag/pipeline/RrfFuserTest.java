package ru.iikuznica.rag.pipeline;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Юнит-тест RRF (обязателен по ТЗ 3.1).
 */
class RrfFuserTest {

    private final RrfFuser fuser = new RrfFuser();

    private SearchCandidate c(String sku) {
        return new SearchCandidate(sku, 1.0, 1.0);
    }

    @Test
    void itemInBothSourcesRanksHigherThanSingleSource() {
        List<String> out = fuser.fuse(
                List.of(c("A"), c("B"), c("C")),
                List.of(),
                List.of(c("B"), c("D")),
                60, 10);
        assertEquals("B", out.get(0), "товар, найденный обоими источниками, должен быть первым");
    }

    @Test
    void emptySourcesGiveEmptyResult() {
        assertTrue(fuser.fuse(List.of(), List.of(), List.of(), 60, 10).isEmpty());
    }

    @Test
    void limitIsRespected() {
        List<String> out = fuser.fuse(
                List.of(c("A"), c("B"), c("C")),
                List.of(c("D"), c("E")),
                List.of(),
                60, 3);
        assertEquals(3, out.size());
    }

    @Test
    void orderMatters() {
        List<String> out = fuser.fuse(
                List.of(c("A"), c("B")),
                List.of(),
                List.of(),
                60, 10);
        assertEquals("A", out.get(0));
        assertEquals("B", out.get(1));
    }
}
