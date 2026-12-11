package com.ramya.shop.reportingservice.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Component
@Validated
@ConfigurationProperties(prefix = "report.worker")
public class ReportWorkerProperties {

    private boolean enabled = true;

    @Min(1000)
    private long pollingIntervalMs = 15000;

    @Min(1)
    private int batchSize = 5;

    @Min(1)
    private int corePoolSize = 2;

    @Min(1)
    private int maxPoolSize = 4;

    @Min(1)
    private int queueCapacity = 10;

    @Min(0)
    private int maxRetries = 3;

    @Min(1000)
    private long recoveryIntervalMs = 30000;

    @Min(60)
    private long leaseDurationSeconds = 300;

    @Min(1000)
    private long initialRetryDelayMs = 10000;

    @Min(1)
    private int retryBackoffMultiplier = 2;

    @Min(1000)
    private long maxRetryDelayMs = 60000;

    @Min(1000)
    private long heartbeatIntervalMs = 60000;

    @Min(1)
    private int heartbeatPoolSize = 2;

    @Min(1)
    private int recoveryBatchSize = 50;

    @AssertTrue(
            message = "Maximum retry delay must be greater than or equal to initial retry delay"
    )
    public boolean isRetryDelayConfigurationValid() {
        return maxRetryDelayMs >= initialRetryDelayMs;
    }


    @AssertTrue(
            message = "Heartbeat interval must not exceed one-third of the lease duration"
    )
    public boolean isHeartbeatConfigurationValid() {

        long maximumHeartbeatIntervalMs =
                (leaseDurationSeconds * 1000L) / 3;

        return heartbeatIntervalMs <= maximumHeartbeatIntervalMs;
    }

}