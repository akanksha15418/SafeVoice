package com.yubi.safevoice.config;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Configures a bounded executor with CallerRuns backpressure for async conversation analysis.
 */
@Configuration
public class AsyncExecutorConfig {

    @Bean(name = "safetyAnalysisExecutor")
    public Executor safetyAnalysisExecutor(
            @Value("${safevoice.async.core-pool-size:4}") int corePoolSize,
            @Value("${safevoice.async.max-pool-size:16}") int maxPoolSize,
            @Value("${safevoice.async.queue-capacity:200}") int queueCapacity
    ) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix("safety-worker-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
}
