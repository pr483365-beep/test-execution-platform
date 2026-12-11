package com.ramya.shop.reportingservice.config;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ReportDownloadPropertiesTest {

    private static ValidatorFactory validatorFactory;

    private static Validator validator;

    private ReportDownloadProperties properties;

    @BeforeAll
    static void initializeValidator() {

        validatorFactory =
                Validation.buildDefaultValidatorFactory();

        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {

        validatorFactory.close();
    }

    @BeforeEach
    void setUp() {

        properties = new ReportDownloadProperties();
    }

    private void assertInvalidProperty(String propertyName) {

        Set<ConstraintViolation<ReportDownloadProperties>>
                violations = validator.validate(properties);

        assertTrue(
                violations.stream().anyMatch(
                        violation -> violation.getPropertyPath()
                                .toString()
                                .equals(propertyName)
                ),
                "Expected validation failure for: " + propertyName
        );
    }

    @Test
    void shouldAcceptDefaultConfiguration() {

        assertTrue(validator.validate(properties).isEmpty());

        assertEquals(2, properties.getCorePoolSize());

        assertEquals(4, properties.getMaxPoolSize());

        assertEquals(10, properties.getQueueCapacity());

        assertEquals(120000L, properties.getTimeoutMs());

        assertEquals(
                30,
                properties.getAwaitTerminationSeconds()
        );
    }

    @Test
    void shouldRejectInvalidCorePoolSize() {

        properties.setCorePoolSize(0);

        assertInvalidProperty("corePoolSize");
    }

    @Test
    void shouldRejectInvalidMaximumPoolSize() {

        properties.setMaxPoolSize(0);

        assertInvalidProperty("maxPoolSize");
    }

    @Test
    void shouldRejectMaximumPoolSizeBelowCorePoolSize() {

        properties.setCorePoolSize(5);

        properties.setMaxPoolSize(4);

        assertInvalidProperty("poolSizeConfigurationValid");
    }

    @Test
    void shouldAcceptEqualCoreAndMaximumPoolSize() {

        properties.setCorePoolSize(4);

        properties.setMaxPoolSize(4);

        assertTrue(validator.validate(properties).isEmpty());
    }

    @Test
    void shouldRejectNegativeQueueCapacity() {

        properties.setQueueCapacity(-1);

        assertInvalidProperty("queueCapacity");
    }

    @Test
    void shouldAcceptZeroQueueCapacity() {

        properties.setQueueCapacity(0);

        assertTrue(validator.validate(properties).isEmpty());
    }

    @Test
    void shouldRejectInvalidTimeout() {

        properties.setTimeoutMs(999);

        assertInvalidProperty("timeoutMs");
    }

    @Test
    void shouldAcceptMinimumTimeout() {

        properties.setTimeoutMs(1000);

        assertTrue(validator.validate(properties).isEmpty());
    }

    @Test
    void shouldRejectInvalidShutdownWaitingPeriod() {

        properties.setAwaitTerminationSeconds(0);

        assertInvalidProperty("awaitTerminationSeconds");
    }
}