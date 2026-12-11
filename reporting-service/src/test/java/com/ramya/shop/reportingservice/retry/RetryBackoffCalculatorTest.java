package com.ramya.shop.reportingservice.retry;

import com.ramya.shop.reportingservice.config.ReportWorkerProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class RetryBackoffCalculatorTest {

    private ReportWorkerProperties workerProperties;

    private RetryBackoffCalculator retryBackoffCalculator;

    @BeforeEach
    void setUp() {

        workerProperties = new ReportWorkerProperties();

        workerProperties.setInitialRetryDelayMs(10000);
        workerProperties.setRetryBackoffMultiplier(2);
        workerProperties.setMaxRetryDelayMs(60000);

        retryBackoffCalculator =
                new RetryBackoffCalculator(workerProperties);
    }


    @ParameterizedTest
    @CsvSource({
            "1, 10000",
            "2, 20000",
            "3, 40000"
    })
    void shouldCalculateExponentialRetryDelay(
            int retryNumber,
            long expectedDelay
    ) {

        long actualDelay =
                retryBackoffCalculator.calculateDelayMs(retryNumber);

        assertEquals(expectedDelay, actualDelay);
    }

    @ParameterizedTest
    @ValueSource(ints = {4, 5, 10, 100, Integer.MAX_VALUE})
    void shouldNotExceedMaximumRetryDelay(int retryNumber) {

        long actualDelay =
                retryBackoffCalculator.calculateDelayMs(retryNumber);

        assertEquals(60000L, actualDelay);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -10, Integer.MIN_VALUE})
    void shouldRejectInvalidRetryNumber(int retryNumber) {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> retryBackoffCalculator.calculateDelayMs(
                        retryNumber
                )
        );

        assertEquals(
                "Retry number must be greater than or equal to 1",
                exception.getMessage()
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 100, Integer.MAX_VALUE})
    void shouldReturnConstantDelayWhenMultiplierIsOne(
            int retryNumber
    ) {

        workerProperties.setRetryBackoffMultiplier(1);

        long actualDelay =
                retryBackoffCalculator.calculateDelayMs(retryNumber);

        assertEquals(10000L, actualDelay);
    }

    @Test
    void shouldPreventNumericOverflow() {

        workerProperties.setInitialRetryDelayMs(
                Long.MAX_VALUE / 2 + 1
        );

        workerProperties.setMaxRetryDelayMs(Long.MAX_VALUE);

        workerProperties.setRetryBackoffMultiplier(2);

        long actualDelay =
                retryBackoffCalculator.calculateDelayMs(2);

        assertEquals(Long.MAX_VALUE, actualDelay);
    }

    @Test
    void shouldReturnMaximumDelayWhenInitialDelayEqualsMaximum() {

        workerProperties.setInitialRetryDelayMs(60000);
        workerProperties.setMaxRetryDelayMs(60000);

        long actualDelay =
                retryBackoffCalculator.calculateDelayMs(3);

        assertEquals(60000L, actualDelay);
    }

    @Test
    void shouldCalculateNextRetryTimestamp() {

        LocalDateTime currentTime =
                LocalDateTime.of(2026, 12, 8, 10, 0, 0);

        LocalDateTime expectedRetryAt =
                currentTime.plusSeconds(20);

        LocalDateTime actualRetryAt =
                retryBackoffCalculator.calculateNextRetryAt(
                        currentTime, 2
                );

        assertEquals(expectedRetryAt, actualRetryAt);
    }

    @Test
    void shouldPreserveMillisecondPrecision() {

        workerProperties.setInitialRetryDelayMs(1500);

        LocalDateTime currentTime =
                LocalDateTime.of(2026, 12, 8, 10, 0, 0);

        LocalDateTime expectedRetryAt =
                currentTime.plusSeconds(1)
                        .plusNanos(500_000_000L);

        LocalDateTime actualRetryAt =
                retryBackoffCalculator.calculateNextRetryAt(
                        currentTime, 1
                );

        assertEquals(expectedRetryAt, actualRetryAt);
    }

    @Test
    void shouldRejectNullCurrentTime() {

        NullPointerException exception = assertThrows(
                NullPointerException.class,
                () -> retryBackoffCalculator.calculateNextRetryAt(
                        null, 1
                )
        );

        assertEquals(
                "Current time must not be null",
                exception.getMessage()
        );
    }


}