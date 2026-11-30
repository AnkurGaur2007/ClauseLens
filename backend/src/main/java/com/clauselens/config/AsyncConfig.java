package com.clauselens.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * Bounded executor for the document pipeline. The queue is deliberately small: uploads fail
 * predictably with a clear failure reason instead of exhausting memory under load.
 */
@Configuration
public class AsyncConfig {

    public static final String PIPELINE_EXECUTOR = "documentPipelineExecutor";

    @Bean(name = PIPELINE_EXECUTOR)
    public ThreadPoolTaskExecutor documentPipelineExecutor(AppProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        int threads = Math.max(1, properties.processing().workerThreads());
        executor.setCorePoolSize(threads);
        executor.setMaxPoolSize(threads);
        executor.setQueueCapacity(Math.max(1, properties.processing().queueCapacity()));
        executor.setThreadNamePrefix("document-pipeline-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
