package com.guitartutorial.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * A dedicated, bounded pool for long-running jobs (Whisper, Ollama), so they never
 * occupy request threads or the shared ForkJoinPool.
 */
@Configuration
@EnableScheduling
public class JobExecutorConfig {

    public static final String JOB_EXECUTOR = "jobExecutor";

    @Bean(name = JOB_EXECUTOR)
    public TaskExecutor jobExecutor(
            @Value("${jobs.concurrency:1}") int concurrency,
            @Value("${jobs.queue-capacity:100}") int queueCapacity,
            @Value("${jobs.synchronous:false}") boolean synchronous) {
        if (synchronous) {
            // Used by tests so that a job has finished when enqueue() returns.
            return new SyncTaskExecutor();
        }
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(concurrency);
        executor.setMaxPoolSize(concurrency);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix("job-");
        executor.setWaitForTasksToCompleteOnShutdown(false);
        executor.initialize();
        return executor;
    }
}
