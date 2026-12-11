package com.ramya.shop.reportingservice.integration;

import com.ramya.shop.reportingservice.config.ReportKafkaConfig;
import com.ramya.shop.reportingservice.config.ReportKafkaProperties;
import com.ramya.shop.reportingservice.consumer.ExecutionCompletedEventConsumer;
import com.ramya.shop.reportingservice.event.ExecutionCompletedEvent;
import com.ramya.shop.reportingservice.exception.ExecutionNotFoundException;
import com.ramya.shop.reportingservice.exception.InvalidExecutionEventException;
import com.ramya.shop.reportingservice.exception.InvalidExecutionStateException;
import com.ramya.shop.reportingservice.exception.ServiceUnavailableException;
import com.ramya.shop.reportingservice.service.AutomaticReportRegistrationService;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.StringDeserializer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;

import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JacksonJsonDeserializer;

import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.ContainerTestUtils;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringJUnitConfig(
        ExecutionCompletedEventIntegrationTest.TestConfig.class
)
@EmbeddedKafka(
        partitions = 1,
        topics = {
                "execution-completed",
                "execution-completed.DLT"
        },
        bootstrapServersProperty = "spring.kafka.bootstrap-servers"
)
@TestPropertySource(properties = {
        "report.kafka.retry-interval-ms=1000",
        "report.kafka.max-retries=2"
})
@DirtiesContext
class ExecutionCompletedEventIntegrationTest {

    private static final String SOURCE_TOPIC =
            "execution-completed";

    private static final String DLT_TOPIC =
            "execution-completed.DLT";

    private static final String GROUP_ID =
            "reporting-integration-test-group";

    @Autowired
    private EmbeddedKafkaBroker embeddedKafkaBroker;

    @Autowired
    private KafkaTemplate<Object, Object> kafkaTemplate;

    @Autowired
    private AutomaticReportRegistrationService
            automaticReportRegistrationService;

    @Autowired
    private KafkaListenerEndpointRegistry listenerRegistry;

    private Consumer<String, byte[]> dltConsumer;

    // --------------------------------------------------
    // Test configuration
    // --------------------------------------------------

    @Configuration
    @EnableKafka
    @Import({
            ReportKafkaConfig.class,
            ExecutionCompletedEventConsumer.class
    })
    static class TestConfig {

        @Bean
        ReportKafkaProperties reportKafkaProperties() {

            ReportKafkaProperties properties =
                    new ReportKafkaProperties();

            properties.setRetryIntervalMs(1000);
            properties.setMaxRetries(2);

            return properties;
        }

        @Bean
        AutomaticReportRegistrationService
        automaticReportRegistrationService() {

            return mock(
                    AutomaticReportRegistrationService.class
            );
        }

        @Bean
        ConcurrentKafkaListenerContainerFactory<Object, Object>
        kafkaListenerContainerFactory(
                EmbeddedKafkaBroker broker,
                DefaultErrorHandler errorHandler) {

            Map<String, Object> properties =
                    new HashMap<>();

            properties.put(
                    ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                    broker.getBrokersAsString()
            );

            properties.put(
                    ConsumerConfig.GROUP_ID_CONFIG,
                    GROUP_ID
            );

            properties.put(
                    ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                    "earliest"
            );

            properties.put(
                    ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG,
                    false
            );

            properties.put(
                    ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
                    ErrorHandlingDeserializer.class
            );

            properties.put(
                    ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
                    ErrorHandlingDeserializer.class
            );

            properties.put(
                    "spring.deserializer.key.delegate.class",
                    StringDeserializer.class
            );

            properties.put(
                    "spring.deserializer.value.delegate.class",
                    JacksonJsonDeserializer.class
            );

            properties.put(
                    "spring.json.trusted.packages",
                    "com.ramya.shop.reportingservice.event"
            );

            properties.put(
                    "spring.json.use.type.headers",
                    false
            );

            properties.put(
                    "spring.json.value.default.type",
                    ExecutionCompletedEvent.class.getName()
            );

            ConcurrentKafkaListenerContainerFactory<Object, Object>
                    factory =
                    new ConcurrentKafkaListenerContainerFactory<>();

            factory.setConsumerFactory(
                    new DefaultKafkaConsumerFactory<>(properties)
            );

            factory.setCommonErrorHandler(errorHandler);

            factory.getContainerProperties().setAckMode(
                    ContainerProperties.AckMode.RECORD
            );

            return factory;
        }
    }

    // --------------------------------------------------
    // Setup and cleanup
    // --------------------------------------------------

    @BeforeEach
    void setUp() {

        reset(automaticReportRegistrationService);

        listenerRegistry.getListenerContainers()
                .forEach(container ->
                        ContainerTestUtils.waitForAssignment(
                                container,
                                1
                        )
                );

        Map<String, Object> consumerProperties =
                KafkaTestUtils.consumerProps(
                        "dlt-test-" + UUID.randomUUID(),
                        "false",
                        embeddedKafkaBroker
                );

        consumerProperties.put(
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                "latest"
        );

        dltConsumer =
                new DefaultKafkaConsumerFactory<>(
                        consumerProperties,
                        new StringDeserializer(),
                        new ByteArrayDeserializer()
                ).createConsumer();

        embeddedKafkaBroker.consumeFromAnEmbeddedTopic(
                dltConsumer,
                true,
                DLT_TOPIC
        );
    }

    @AfterEach
    void tearDown() {

        if (dltConsumer != null) {

            dltConsumer.close(Duration.ofSeconds(5));
        }
    }

    // --------------------------------------------------
    // Successful event processing
    // --------------------------------------------------

    @Test
    void shouldConsumeValidExecutionCompletedEvent()
            throws Exception {

        ExecutionCompletedEvent event = createEvent();

        RecordMetadata metadata = publishEvent(event);

        verify(
                automaticReportRegistrationService,
                timeout(10000).times(1)
        ).processExecutionCompletedEvent(
                argThat(received ->
                        received != null
                                && event.getEventId().equals(
                                received.getEventId()
                        )
                                && event.getExecutionId().equals(
                                received.getExecutionId()
                        )
                                && event.getExecutionRevision().equals(
                                received.getExecutionRevision()
                        )
                                && event.getStatus().equals(
                                received.getStatus()
                        )
                )
        );

        awaitCommittedOffset(metadata);

        verifyNoMoreInteractions(
                automaticReportRegistrationService
        );

        assertNoDeadLetterMessage();
    }

    // --------------------------------------------------
    // Retryable failures
    // --------------------------------------------------

    @Test
    void shouldRetryTemporaryFailureAndSucceed()
            throws Exception {

        ExecutionCompletedEvent event = createEvent();

        doThrow(
                new ServiceUnavailableException(
                        "Execution service unavailable"
                )
        ).doNothing()
                .when(automaticReportRegistrationService)
                .processExecutionCompletedEvent(any());

        RecordMetadata metadata = publishEvent(event);

        verify(
                automaticReportRegistrationService,
                timeout(15000).times(2)
        ).processExecutionCompletedEvent(any());

        awaitCommittedOffset(metadata);

        verify(
                automaticReportRegistrationService,
                times(2)
        ).processExecutionCompletedEvent(any());

        assertNoDeadLetterMessage();
    }

    @ParameterizedTest
    @MethodSource("retryableExceptions")
    void shouldPublishToDltAfterRetriesAreExhausted(
            RuntimeException failure)
            throws Exception {

        ExecutionCompletedEvent event = createEvent();

        doThrow(failure)
                .when(automaticReportRegistrationService)
                .processExecutionCompletedEvent(any());

        RecordMetadata metadata = publishEvent(event);

        ConsumerRecord<String, byte[]> deadLetter =
                awaitDeadLetterMessage();

        assertEquals(
                String.valueOf(event.getExecutionId()),
                deadLetter.key()
        );

        assertOriginalTopic(deadLetter);

        assertExceptionHeaders(deadLetter);

        String payload = new String(
                deadLetter.value(),
                StandardCharsets.UTF_8
        );

        assertTrue(payload.contains(event.getEventId()));

        awaitCommittedOffset(metadata);

        verify(
                automaticReportRegistrationService,
                times(3)
        ).processExecutionCompletedEvent(any());
    }

    // --------------------------------------------------
    // Non-retryable failures
    // --------------------------------------------------

    @ParameterizedTest
    @MethodSource("nonRetryableExceptions")
    void shouldImmediatelyPublishPermanentFailureToDlt(
            RuntimeException failure)
            throws Exception {

        ExecutionCompletedEvent event = createEvent();

        doThrow(failure)
                .when(automaticReportRegistrationService)
                .processExecutionCompletedEvent(any());

        RecordMetadata metadata = publishEvent(event);

        ConsumerRecord<String, byte[]> deadLetter =
                awaitDeadLetterMessage();

        assertEquals(
                String.valueOf(event.getExecutionId()),
                deadLetter.key()
        );

        assertOriginalTopic(deadLetter);

        assertExceptionHeaders(deadLetter);

        awaitCommittedOffset(metadata);

        verify(
                automaticReportRegistrationService,
                times(1)
        ).processExecutionCompletedEvent(any());
    }

    // --------------------------------------------------
    // Deserialization failure
    // --------------------------------------------------

    @Test
    void shouldPreserveMalformedJsonInDeadLetterTopic()
            throws Exception {

        byte[] malformedPayload =
                "{invalid-json".getBytes(
                        StandardCharsets.UTF_8
                );

        String key = "malformed-event";

        RecordMetadata metadata =
                kafkaTemplate.send(
                        SOURCE_TOPIC,
                        key,
                        malformedPayload
                ).get(
                        10,
                        TimeUnit.SECONDS
                ).getRecordMetadata();

        ConsumerRecord<String, byte[]> deadLetter =
                awaitDeadLetterMessage();

        assertEquals(
                key,
                deadLetter.key()
        );

        assertArrayEquals(
                malformedPayload,
                deadLetter.value()
        );

        assertOriginalTopic(deadLetter);

        assertExceptionHeaders(deadLetter);

        awaitCommittedOffset(metadata);

        verifyNoInteractions(
                automaticReportRegistrationService
        );
    }

    // --------------------------------------------------
    // Verify processing continues after DLT recovery
    // --------------------------------------------------

    @Test
    void shouldContinueProcessingAfterPermanentFailure()
            throws Exception {

        ExecutionCompletedEvent invalidEvent =
                createEvent();

        ExecutionCompletedEvent validEvent =
                createEvent();

        doAnswer(invocation -> {

            ExecutionCompletedEvent received =
                    invocation.getArgument(0);

            if (invalidEvent.getEventId().equals(
                    received.getEventId())) {

                throw new InvalidExecutionEventException(
                        "Invalid event"
                );
            }

            return null;

        }).when(automaticReportRegistrationService)
                .processExecutionCompletedEvent(any());

        RecordMetadata invalidMetadata =
                publishEvent(invalidEvent);

        ConsumerRecord<String, byte[]> deadLetter =
                awaitDeadLetterMessage();

        String payload = new String(
                deadLetter.value(),
                StandardCharsets.UTF_8
        );

        assertTrue(
                payload.contains(invalidEvent.getEventId())
        );

        awaitCommittedOffset(invalidMetadata);

        RecordMetadata validMetadata =
                publishEvent(validEvent);

        verify(
                automaticReportRegistrationService,
                timeout(10000).times(1)
        ).processExecutionCompletedEvent(
                argThat(received ->
                        received != null
                                && validEvent.getEventId().equals(
                                received.getEventId()
                        )
                )
        );

        awaitCommittedOffset(validMetadata);

        verify(
                automaticReportRegistrationService,
                times(2)
        ).processExecutionCompletedEvent(any());

        assertNoDeadLetterMessage();
    }

    // --------------------------------------------------
    // Exception sources
    // --------------------------------------------------

    private static Stream<RuntimeException>
    retryableExceptions() {

        return Stream.of(

                new ServiceUnavailableException(
                        "Execution service unavailable"
                ),

                new DataIntegrityViolationException(
                        "Concurrent report registration"
                ),

                new PessimisticLockingFailureException(
                        "Database lock unavailable"
                ),

                new RuntimeException(
                        "Unexpected processing failure"
                )
        );
    }

    private static Stream<RuntimeException>
    nonRetryableExceptions() {

        return Stream.of(

                new InvalidExecutionEventException(
                        "Invalid completion event"
                ),

                new ExecutionNotFoundException(
                        "Execution not found"
                ),

                new InvalidExecutionStateException(
                        "Invalid execution state"
                )
        );
    }

    // --------------------------------------------------
    // Helper methods
    // --------------------------------------------------

    private ExecutionCompletedEvent createEvent() {

        ExecutionCompletedEvent event =
                new ExecutionCompletedEvent();

        event.setEventId(
                UUID.randomUUID().toString()
        );

        event.setExecutionId(101L);
        event.setExecutionName("Kafka Integration Testing");
        event.setProjectId(1L);
        event.setTestSuiteId(2L);
        event.setEnvironment("QA");
        event.setStartedBy(3L);
        event.setTotalTestCases(5);
        event.setPassedCount(5);
        event.setFailedCount(0);
        event.setBlockedCount(0);
        event.setNotRunCount(0);
        event.setStatus("PASSED");
        event.setStartedAt("2026-12-10T10:00:00");
        event.setCompletedAt("2026-12-10T11:00:00");
        event.setExecutionRevision(1L);

        return event;
    }

    private RecordMetadata publishEvent(
            ExecutionCompletedEvent event)
            throws Exception {

        return kafkaTemplate.send(
                SOURCE_TOPIC,
                String.valueOf(event.getExecutionId()),
                event
        ).get(
                10,
                TimeUnit.SECONDS
        ).getRecordMetadata();
    }

    private ConsumerRecord<String, byte[]>
    awaitDeadLetterMessage() {

        return KafkaTestUtils.getSingleRecord(
                dltConsumer,
                DLT_TOPIC,
                Duration.ofSeconds(20)
        );
    }

    private void assertNoDeadLetterMessage() {

        assertTrue(
                dltConsumer.poll(
                        Duration.ofSeconds(2)
                ).isEmpty()
        );
    }

    private void assertOriginalTopic(
            ConsumerRecord<String, byte[]> record) {

        var header = record.headers().lastHeader(
                KafkaHeaders.DLT_ORIGINAL_TOPIC
        );

        assertNotNull(header);

        assertEquals(
                SOURCE_TOPIC,
                new String(
                        header.value(),
                        StandardCharsets.UTF_8
                )
        );
    }

    private void assertExceptionHeaders(
            ConsumerRecord<String, byte[]> record) {

        assertNotNull(
                record.headers().lastHeader(
                        KafkaHeaders.DLT_EXCEPTION_FQCN
                )
        );

        assertNotNull(
                record.headers().lastHeader(
                        KafkaHeaders.DLT_EXCEPTION_MESSAGE
                )
        );
    }

    private void awaitCommittedOffset(
            RecordMetadata metadata)
            throws Exception {

        Map<String, Object> adminProperties =
                Map.of(
                        AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG,
                        embeddedKafkaBroker.getBrokersAsString()
                );

        TopicPartition partition =
                new TopicPartition(
                        metadata.topic(),
                        metadata.partition()
                );

        long expectedOffset =
                metadata.offset() + 1;

        try (AdminClient admin =
                     AdminClient.create(adminProperties)) {

            awaitCondition(
                    () -> {

                        try {

                            Map<TopicPartition, OffsetAndMetadata>
                                    offsets =
                                    admin.listConsumerGroupOffsets(
                                                    GROUP_ID
                                            ).partitionsToOffsetAndMetadata()
                                            .get(
                                                    3,
                                                    TimeUnit.SECONDS
                                            );

                            OffsetAndMetadata committed =
                                    offsets.get(partition);

                            return committed != null
                                    && committed.offset()
                                    >= expectedOffset;

                        } catch (Exception exception) {

                            return false;
                        }
                    },
                    Duration.ofSeconds(15)
            );
        }
    }

    private void awaitCondition(
            BooleanSupplier condition,
            Duration timeout)
            throws InterruptedException {

        long deadline =
                System.nanoTime() + timeout.toNanos();

        while (System.nanoTime() < deadline) {

            if (condition.getAsBoolean()) {

                return;
            }

            Thread.sleep(100);
        }

        fail("Expected condition was not satisfied within "
                + timeout);
    }
}