package com.ramya.shop.reportingservice.config;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class ReportKafkaPropertiesTest {

    private static ValidatorFactory validatorFactory;

    private static Validator validator;

    @BeforeAll
    static void setUp() {

        validatorFactory =
                Validation.buildDefaultValidatorFactory();

        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void tearDown() {

        validatorFactory.close();
    }

    @Test
    void shouldHaveCorrectDefaultValues() {

        ReportKafkaProperties properties =
                new ReportKafkaProperties();

        assertEquals(
                5000L,
                properties.getRetryIntervalMs()
        );

        assertEquals(
                3L,
                properties.getMaxRetries()
        );
    }

    @Test
    void shouldAcceptDefaultConfiguration() {

        ReportKafkaProperties properties =
                new ReportKafkaProperties();

        assertTrue(
                validator.validate(properties).isEmpty()
        );
    }

    @ParameterizedTest
    @ValueSource(longs = {-1000, -1, 0, 999})
    void shouldRejectInvalidRetryInterval(long interval) {

        ReportKafkaProperties properties =
                new ReportKafkaProperties();

        properties.setRetryIntervalMs(interval);

        assertFalse(
                validator.validateProperty(
                        properties,
                        "retryIntervalMs"
                ).isEmpty()
        );
    }

    @ParameterizedTest
    @ValueSource(longs = {1000, 5000, 10000})
    void shouldAcceptValidRetryInterval(long interval) {

        ReportKafkaProperties properties =
                new ReportKafkaProperties();

        properties.setRetryIntervalMs(interval);

        assertTrue(
                validator.validate(properties).isEmpty()
        );
    }

    @ParameterizedTest
    @ValueSource(longs = {-1, -10})
    void shouldRejectNegativeMaxRetries(long retries) {

        ReportKafkaProperties properties =
                new ReportKafkaProperties();

        properties.setMaxRetries(retries);

        assertFalse(
                validator.validateProperty(
                        properties,
                        "maxRetries"
                ).isEmpty()
        );
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 1, 3, 5})
    void shouldAcceptValidMaxRetries(long retries) {

        ReportKafkaProperties properties =
                new ReportKafkaProperties();

        properties.setMaxRetries(retries);

        assertTrue(
                validator.validate(properties).isEmpty()
        );
    }
}