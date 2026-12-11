package ru.iikuznica.rag.pipeline;

import org.junit.jupiter.api.Test;
import ru.iikuznica.rag.domain.Product;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Юнит-тест пост-проверки ответа LLM (ТЗ 12.3).
 */
class HallucinationGuardTest {

    private final HallucinationGuard guard = new HallucinationGuard();

    private Product p(String sku) {
        return Product.builder().sku(sku).name("n").category("c").description("d").build();
    }

    @Test
    void hallucinatedSkuIsRemoved() {
        List<LlmItem> llm = List.of(
                new LlmItem("SKU-A", "ok"),
                new LlmItem("SKU-GHOST", "галлюцинация"));
        List<LlmItem> out = guard.filter(llm, List.of(p("SKU-A")));
        assertEquals(1, out.size());
        assertEquals("SKU-A", out.get(0).sku());
    }

    @Test
    void emptyAllowedGivesEmpty() {
        assertTrue(guard.filter(List.of(new LlmItem("SKU-A", "x")), List.of()).isEmpty());
    }

    @Test
    void nullItemsHandled() {
        assertTrue(guard.filter(null, List.of(p("SKU-A"))).isEmpty());
    }
}
