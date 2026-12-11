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
@ConfigurationProperties(prefix = "report.download")
public class ReportDownloadProperties {

    @Min(1)
    private int corePoolSize = 2;

    @Min(1)
    private int maxPoolSize = 4;

    @Min(0)
    private int queueCapacity = 10;

    @Min(1000)
    private long timeoutMs = 120000;

    @Min(1)
    private int awaitTerminationSeconds = 30;

    @AssertTrue(
            message = "Download max pool size must be greater than "
                    + "or equal to core pool size"
    )
    public boolean isPoolSizeConfigurationValid() {

        return maxPoolSize >= corePoolSize;
    }
}