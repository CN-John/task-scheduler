package com.john3.executor.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/** Handler 执行线程池配置 */
@Configuration
public class ExecutorConfig {

    @Bean("jobHandlerExecutor")
    public ThreadPoolTaskExecutor jobHandlerExecutor(ExecutorProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getMaxThreads());
        executor.setMaxPoolSize(properties.getMaxThreads() * 2);
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("job-handler-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.initialize();
        return executor;
    }
}
