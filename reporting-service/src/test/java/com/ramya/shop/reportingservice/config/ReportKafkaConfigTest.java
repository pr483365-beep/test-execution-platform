package com.ramya.shop.reportingservice.config;

import com.ramya.shop.reportingservice.exception.ExecutionNotFoundException;
import com.ramya.shop.reportingservice.exception.InvalidExecutionEventException;
import com.ramya.shop.reportingservice.exception.InvalidExecutionStateException;
import com.ramya.shop.reportingservice.exception.ServiceUnavailableException;

import org.apache.kafka.clients.producer.ProducerConfig;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.DeserializationException;

import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReportKafkaConfigTest {

    private ReportKafkaConfig config;

    @BeforeEach
    void setUp() {

        ReportKafkaProperties properties =
                new ReportKafkaProperties();

        properties.setRetryIntervalMs(5000);
        properties.setMaxRetries(3);

        config = new ReportKafkaConfig(properties);

        ReflectionTestUtils.setField(
                config,
                "bootstrapServers",
                "localhost:9092"
        );
    }

    @Test
    void shouldCreateKafkaProducerFactory() {

        ProducerFactory<Object, Object> factory =
                config.kafkaProducerFactory();

        assertNotNull(factory);
    }

    @Test
    void shouldConfigureCorrectBootstrapServers() {

        Map<String, Object> properties =
                config.kafkaProducerFactory()
                        .getConfigurationProperties();

        assertEquals(
                "localhost:9092",
                properties.get(
                        ProducerConfig.BOOTSTRAP_SERVERS_CONFIG
                )
        );
    }

    @Test
    void shouldConfigureAcknowledgmentMode() {

        Map<String, Object> properties =
                config.kafkaProducerFactory()
                        .getConfigurationProperties();

        assertEquals(
                "all",
                properties.get(ProducerConfig.ACKS_CONFIG)
        );
    }

    @Test
    void shouldEnableProducerIdempotence() {

        Map<String, Object> properties =
                config.kafkaProducerFactory()
                        .getConfigurationProperties();

        assertEquals(
                true,
                properties.get(
                        ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG
                )
        );
    }

    @Test
    void shouldConfigureProducerRetries() {

        Map<String, Object> properties =
                config.kafkaProducerFactory()
                        .getConfigurationProperties();

        assertEquals(
                3,
                properties.get(ProducerConfig.RETRIES_CONFIG)
        );
    }

    @Test
    void shouldCreateKafkaTemplate() {

        ProducerFactory<Object, Object> factory =
                config.kafkaProducerFactory();

        KafkaTemplate<Object, Object> template =
                config.kafkaTemplate(factory);

        assertNotNull(template);

        assertSame(
                factory,
                template.getProducerFactory()
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldCreateDeadLetterPublishingRecoverer() {

        KafkaTemplate<Object, Object> template =
                mock(KafkaTemplate.class);

        DeadLetterPublishingRecoverer recoverer =
                config.deadLetterPublishingRecoverer(template);

        assertNotNull(recoverer);
    }

    @Test
    void shouldCreateDefaultErrorHandler() {

        DeadLetterPublishingRecoverer recoverer =
                mock(DeadLetterPublishingRecoverer.class);

        DefaultErrorHandler errorHandler =
                config.kafkaErrorHandler(recoverer);

        assertNotNull(errorHandler);
    }

    @Test
    void shouldAcknowledgeSuccessfullyRecoveredRecord() {

        DefaultErrorHandler handler =
                config.kafkaErrorHandler(
                        mock(DeadLetterPublishingRecoverer.class)
                );

        assertTrue(handler.isAckAfterHandle());
    }

    @Test
    void shouldUseSeekBasedErrorHandling() {

        DefaultErrorHandler handler =
                config.kafkaErrorHandler(
                        mock(DeadLetterPublishingRecoverer.class)
                );

        assertTrue(handler.seeksAfterHandling());
    }

}