package ru.iikuznica.rag.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI().info(new Info()
                .title("ИИкузница — RAG-помощник продаж")
                .version("v1")
                .description("Поисково-консультационный помощник по каталогу инструментов. " +
                        "Поиск: гибридный (dense + BM25) -> RRF -> реранк -> LLM с обоснованием."));
    }
}
