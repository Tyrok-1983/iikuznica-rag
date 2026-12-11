package ru.iikuznica.rag.pipeline;

/**
 * Транзиентная ошибка вызова LLM (таймаут соединения, HTTP 429/5xx) —
 * сигнал для Retry. Неисправимые ошибки (400, 401) ретраю не подлежат.
 */
public class TransientLlmException extends RuntimeException {

    public TransientLlmException(String message, Throwable cause) {
        super(message, cause);
    }
}
