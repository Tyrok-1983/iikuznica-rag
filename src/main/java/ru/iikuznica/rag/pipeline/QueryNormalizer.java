package ru.iikuznica.rag.pipeline;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * Нормализация запроса: trim, приведение к нижнему регистру, схлопывание
 * пробелов, вырезание лишней пунктуации. Дублирует методы commons-lang3 нет.
 */
@Service
public class QueryNormalizer {

    public String normalize(String raw) {
        if (StringUtils.isBlank(raw)) {
            return "";
        }
        String s = raw.toLowerCase(Locale.ROOT).trim();
        s = s.replaceAll("[^\\p{L}\\p{N}\\s-]+", " ");
        s = s.replaceAll("\\s+", " ").trim();
        return s;
    }
}
