package com.conversor.pedra.media.shared.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Configuration
public class WorkerConfig {

    @Bean(name = "mediaWorkerExecutor", destroyMethod = "shutdown")
    public ExecutorService mediaWorkerExecutor(MediaProperties properties) {
        return new ThreadPoolExecutor(
                properties.maxConcurrentJobs(),
                properties.maxConcurrentJobs(),
                0L,
                TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(properties.maxQueuedJobs()),
                Thread.ofPlatform().name("media-worker-", 1).factory(),
                new ThreadPoolExecutor.AbortPolicy()
        );
    }
}