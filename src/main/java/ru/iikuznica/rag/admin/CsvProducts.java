package ru.iikuznica.rag.admin;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;
import ru.iikuznica.rag.domain.Product;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PushbackInputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Чтение CSV: разделитель ";", UTF-8 (с BOM или без), колонки
 * sku;name;category;description (ТЗ 11.1). Разбор на Apache Commons CSV —
 * корректная обработка кавычек и разделителя внутри значений. Пустые строки
 * пропускаются, строки без SKU — ошибка парсинга.
 */
@Component
public class CsvProducts {

    private static final String[] REQUIRED = {"sku", "name", "category", "description"};

    public List<Product> parse(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            return read(stripBom(in));
        } catch (IOException e) {
            throw new CsvParseException("не удалось прочитать файл: " + e.getMessage());
        }
    }

    public List<Product> parse(InputStream stream) {
        try {
            return read(stripBom(stream));
        } catch (IOException e) {
            throw new CsvParseException("не удалось прочитать поток: " + e.getMessage());
        }
    }

    private List<Product> read(Reader reader) throws IOException {
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setDelimiter(';')
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .build();
        try (CSVParser parser = CSVParser.parse(reader, format)) {
            validateHeader(parser.getHeaderMap());
            List<Product> out = new ArrayList<>();
            for (CSVRecord record : parser) {
                out.add(toProduct(record));
            }
            return out;
        }
    }

    private Product toProduct(CSVRecord record) {
        try {
            String sku = record.get("sku");
            if (sku.isBlank()) {
                throw new CsvParseException("строка " + record.getRecordNumber() + ": пустой sku");
            }
            return Product.builder()
                    .sku(sku)
                    .name(record.get("name"))
                    .category(record.get("category"))
                    .description(record.get("description"))
                    .build();
        } catch (IllegalArgumentException e) {
            throw new CsvParseException("строка " + record.getRecordNumber() + ": ожидается минимум 4 колонки");
        }
    }

    private void validateHeader(Map<String, Integer> header) {
        List<String> actual = List.copyOf(header.keySet());
        for (int i = 0; i < REQUIRED.length; i++) {
            String col = i < actual.size() ? actual.get(i) : null;
            if (col == null || !REQUIRED[i].equalsIgnoreCase(col.trim())) {
                throw new CsvParseException("колонка " + i + " должна быть '" + REQUIRED[i]
                        + "', фактически: '" + (col == null ? "нет" : col) + "'");
            }
        }
    }

    /** Читатель без BOM: UTF-8 BOM срезается, иначе заголовок не совпадёт. */
    private Reader stripBom(InputStream in) throws IOException {
        PushbackInputStream pb = new PushbackInputStream(in, 3);
        byte[] bom = new byte[3];
        int read = pb.read(bom);
        if (read < 3 || bom[0] != (byte) 0xEF || bom[1] != (byte) 0xBB || bom[2] != (byte) 0xBF) {
            pb.unread(bom, 0, Math.max(read, 0));
        }
        return new InputStreamReader(pb, StandardCharsets.UTF_8);
    }
}
