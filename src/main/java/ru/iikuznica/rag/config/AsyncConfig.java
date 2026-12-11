package ru.iikuznica.rag.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.support.TaskExecutorAdapter;

import java.util.concurrent.Executors;

/**
 * Фоновые задачи (переиндексация) выполняются на виртуальных потоках Java 21
 * в отдельном executor — не в общем пуле Tomcat.
 */
@Configuration
public class AsyncConfig {

    @Bean(name = "backgroundExecutor")
    public TaskExecutor backgroundExecutor() {
        return new TaskExecutorAdapter(Executors.newVirtualThreadPerTaskExecutor());
    }
}
