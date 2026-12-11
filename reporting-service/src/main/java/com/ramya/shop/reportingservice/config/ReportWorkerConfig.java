package com.ramya.shop.reportingservice.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

import java.util.concurrent.ThreadPoolExecutor;

@Configuration
@EnableScheduling
@RequiredArgsConstructor
public class ReportWorkerConfig {

    private final ReportWorkerProperties workerProperties;

    @Bean(name = "reportGenerationExecutor")
    public ThreadPoolTaskExecutor reportGenerationExecutor() {

        validateWorkerConfiguration();

        ThreadPoolTaskExecutor executor =
                new ThreadPoolTaskExecutor();

        executor.setCorePoolSize(
                workerProperties.getCorePoolSize()
        );

        executor.setMaxPoolSize(
                workerProperties.getMaxPoolSize()
        );

        executor.setQueueCapacity(
                workerProperties.getQueueCapacity()
        );

        executor.setThreadNamePrefix("report-worker-");

        executor.setRejectedExecutionHandler(
                new ThreadPoolExecutor.AbortPolicy()
        );

        executor.setWaitForTasksToCompleteOnShutdown(true);

        executor.setAwaitTerminationSeconds(60);

        return executor;
    }

    private void validateWorkerConfiguration() {

        if (workerProperties.getMaxPoolSize()
                < workerProperties.getCorePoolSize()) {

            throw new IllegalStateException(
                    "Maximum pool size must be greater than "
                            + "or equal to core pool size"
            );
        }
    }

    @Bean(
            name = "reportHeartbeatExecutor",
            destroyMethod = "shutdown"
    )
    public ScheduledExecutorService reportHeartbeatExecutor() {

        AtomicInteger threadCounter = new AtomicInteger(0);

        ThreadFactory threadFactory = runnable -> {

            Thread thread = new Thread(
                    runnable,
                    "report-heartbeat-"
                            + threadCounter.incrementAndGet()
            );

            thread.setDaemon(false);

            return thread;
        };

        ScheduledThreadPoolExecutor executor =
                new ScheduledThreadPoolExecutor(
                        workerProperties.getHeartbeatPoolSize(),
                        threadFactory
                );

        executor.setRemoveOnCancelPolicy(true);

        executor.setContinueExistingPeriodicTasksAfterShutdownPolicy(false);

        executor.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);

        return executor;
    }
}