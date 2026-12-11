package ru.iikuznica.rag.admin;

/** Битый CSV или неверные колонки (ТЗ 11.4: контрактный тест обязателен). */
public class CsvParseException extends RuntimeException {

    public CsvParseException(String message) {
        super(message);
    }
}
