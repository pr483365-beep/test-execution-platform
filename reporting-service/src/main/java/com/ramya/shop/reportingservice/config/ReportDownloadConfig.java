package com.ramya.shop.reportingservice.config;

import lombok.RequiredArgsConstructor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

@Configuration
@RequiredArgsConstructor
public class ReportDownloadConfig {

    private final ReportDownloadProperties downloadProperties;

    @Bean(name = "reportDownloadExecutor")
    public ThreadPoolTaskExecutor reportDownloadExecutor() {

        ThreadPoolTaskExecutor executor =
                new ThreadPoolTaskExecutor();

        executor.setCorePoolSize(
                downloadProperties.getCorePoolSize()
        );

        executor.setMaxPoolSize(
                downloadProperties.getMaxPoolSize()
        );

        executor.setQueueCapacity(
                downloadProperties.getQueueCapacity()
        );

        executor.setThreadNamePrefix("report-download-");

        executor.setRejectedExecutionHandler(
                new ThreadPoolExecutor.AbortPolicy()
        );

        executor.setWaitForTasksToCompleteOnShutdown(true);

        executor.setAwaitTerminationSeconds(
                downloadProperties.getAwaitTerminationSeconds()
        );

        return executor;
    }
}