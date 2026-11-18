package com.website.drrobertwebsite.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean(name = "emailTaskExecutor")
    public Executor emailTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();

        // Keep a small pool of core threads for everyday use
        executor.setCorePoolSize(5);

        // Never spawn more than 10 threads for sending emails
        executor.setMaxPoolSize(10);

        // Queue up to 100 emails if all 10 threads are busy
        executor.setQueueCapacity(100);

        // If the queue is full (100+ emails waiting), reject the task instead of crashing the JVM
        executor.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy());

        executor.setThreadNamePrefix("EmailWorker-");
        executor.initialize();
        return executor;
    }
}