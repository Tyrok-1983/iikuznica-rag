package ru.iikuznica.rag.pipeline;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import ru.iikuznica.rag.config.CacheProperties;
import ru.iikuznica.rag.domain.Synonym;
import ru.iikuznica.rag.repository.SynonymRepository;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Fallback кэша (ТЗ 7): Redis падает — прямой запрос в БД, поиск не умирает.
 * CacheProperties — реальный экземпляр (value-класс), не мок.
 */
@ExtendWith(MockitoExtension.class)
class SynonymServiceFallbackTest {

    @Mock
    StringRedisTemplate redis;
    @Mock
    ValueOperations<String, String> valueOps;
    @Mock
    SynonymRepository repository;

    private SynonymService service;

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(valueOps);
        CacheProperties cacheProps = new CacheProperties(1L, 60L);
        service = new SynonymService(repository, redis, cacheProps,
                new ObjectMapper());
    }

    @Test
    void redisDownFallsBackToDb() {
        when(valueOps.get(anyString())).thenThrow(new RuntimeException("redis down"));
        when(repository.findAll()).thenReturn(List.of(
                Synonym.builder().slang("бормашка").canonical("дрель-шуруповёрт").build()));

        String out = service.expand("бормашка с подсветкой");
        assertTrue(out.contains("дрель-шуруповёрт"), "фолбэк на БД должен подставить синоним");
    }

    @Test
    void redisMissLoadsFromDbAndCaches() {
        when(valueOps.get(anyString())).thenReturn(null);
        when(repository.findAll()).thenReturn(List.of(
                Synonym.builder().slang("ватерпас").canonical("уровень").build()));

        String out = service.expand("ватерпас 120");
        assertTrue(out.contains("уровень"));
        verify(valueOps).set(anyString(), anyString(), any(Duration.class));
    }
}
