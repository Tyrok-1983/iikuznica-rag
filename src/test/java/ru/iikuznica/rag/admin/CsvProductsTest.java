package ru.iikuznica.rag.admin;

import org.junit.jupiter.api.Test;
import ru.iikuznica.rag.domain.Product;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Контрактный тест CSV (ТЗ 11.4): валидный и битый файл.
 */
class CsvProductsTest {

    private final CsvProducts parser = new CsvProducts();

    private ByteArrayInputStream stream(String content) {
        return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void validCsvWithBomParses() {
        String csv = "\ufeffsku;name;category;description\n" +
                "SKU-1;Дрель Bosch;Дрели и шуруповёрты;бормашка с подсветкой\n";
        List<Product> out = parser.parse(stream(csv));
        assertEquals(1, out.size());
        assertEquals("SKU-1", out.get(0).getSku());
        assertEquals("Дрели и шуруповёрты", out.get(0).getCategory());
    }

    @Test
    void wrongColumnsFails() {
        String csv = "sku;name;category\nSKU-1;a;b\n";
        assertThrows(CsvParseException.class, () -> parser.parse(stream(csv)));
    }

    @Test
    void blankSkuFails() {
        String csv = "sku;name;category;description\n;a;b;c\n";
        assertThrows(CsvParseException.class, () -> parser.parse(stream(csv)));
    }

    @Test
    void emptyFileFails() {
        assertThrows(CsvParseException.class, () -> parser.parse(stream("")));
    }

    @Test
    void blankLinesSkipped() {
        String csv = "sku;name;category;description\n\nSKU-1;a;b;c\n\n";
        assertEquals(1, parser.parse(stream(csv)).size());
    }
}
