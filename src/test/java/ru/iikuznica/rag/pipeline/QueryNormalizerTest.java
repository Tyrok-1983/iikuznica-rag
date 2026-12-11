package ru.iikuznica.rag.pipeline;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QueryNormalizerTest {

    private final QueryNormalizer n = new QueryNormalizer();

    @Test
    void lowercasesAndTrims() {
        assertEquals("дрель шуруповерт", n.normalize("  Дрель Шуруповерт  "));
    }

    @Test
    void collapsesWhitespace() {
        assertEquals("а б", n.normalize("а     б"));
    }

    @Test
    void stripsPunctuation() {
        assertEquals("что взять чтобы повесить полку", n.normalize("что взять, чтобы повесить полку!"));
    }

    @Test
    void blankIsEmpty() {
        assertEquals("", n.normalize("   "));
    }

}
