package com.ramya.shop.reportingservice.config;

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
@ConfigurationProperties(prefix = "report.kafka")
public class ReportKafkaProperties {

    @Min(1000)
    private long retryIntervalMs = 5000;

    @Min(0)
    private long maxRetries = 3;
}