package com.ramya.shop.reportingservice.config;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.AssertTrue;

@Getter
@Setter
@Component
@Validated
@ConfigurationProperties(prefix = "storage.s3")
public class S3Properties {

    @NotBlank(message = "S3 bucket name must not be blank")
    private String bucketName;

    @NotBlank(message = "S3 region must not be blank")
    private String region;

    private String endpoint;

    private String accessKey;

    private String secretKey;

    private boolean pathStyleAccess;

    @Min(1000)
    private long connectionTimeoutMs = 5000;

    @Min(1000)
    private long socketTimeoutMs = 30000;

    @Min(1000)
    private long connectionAcquisitionTimeoutMs = 5000;

    @Min(1000)
    private long apiCallTimeoutMs = 60000;

    @Min(1000)
    private long apiCallAttemptTimeoutMs = 20000;

    @Min(1)
    private int maxConnections = 20;

    @AssertTrue(
            message = "S3 API call attempt timeout must not exceed "
                    + "API call timeout"
    )
    public boolean isApiTimeoutConfigurationValid() {

        return apiCallAttemptTimeoutMs <= apiCallTimeoutMs;
    }
}