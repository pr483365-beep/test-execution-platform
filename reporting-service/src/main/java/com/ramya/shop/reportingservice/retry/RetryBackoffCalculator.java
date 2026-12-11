package com.ramya.shop.reportingservice.retry;

import com.ramya.shop.reportingservice.config.ReportWorkerProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class RetryBackoffCalculator {

    private final ReportWorkerProperties workerProperties;

    public long calculateDelayMs(int retryNumber) {

        if (retryNumber < 1) {
            throw new IllegalArgumentException(
                    "Retry number must be greater than or equal to 1"
            );
        }

        long delay = workerProperties.getInitialRetryDelayMs();

        long maxDelay = workerProperties.getMaxRetryDelayMs();

        int multiplier = workerProperties.getRetryBackoffMultiplier();

        if (multiplier == 1) {
            return Math.min(delay, maxDelay);
        }

        for (int attempt = 1; attempt < retryNumber; attempt++) {

            if (delay >= maxDelay) {
                return maxDelay;
            }

            if (delay > maxDelay / multiplier) {
                return maxDelay;
            }

            delay = delay * multiplier;
        }

        return Math.min(delay, maxDelay);
    }

    public LocalDateTime calculateNextRetryAt(
            LocalDateTime currentTime,
            int retryNumber
    ) {

        Objects.requireNonNull(
                currentTime,
                "Current time must not be null"
        );

        long delayMs = calculateDelayMs(retryNumber);

        return currentTime
                .plusSeconds(delayMs / 1000)
                .plusNanos((delayMs % 1000) * 1_000_000L);
    }
}