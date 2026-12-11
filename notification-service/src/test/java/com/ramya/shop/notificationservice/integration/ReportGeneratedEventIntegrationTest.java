package com.ramya.shop.notificationservice.integration;

import com.ramya.shop.notificationservice.config.ReportNotificationKafkaConfig;
import com.ramya.shop.notificationservice.consumer.ReportGeneratedEventConsumer;
import com.ramya.shop.notificationservice.event.ReportGeneratedEvent;
import com.ramya.shop.notificationservice.exception.InvalidNotificationEventException;
import com.ramya.shop.notificationservice.service.ExecutionCompletionNotificationService;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;

import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringSerializer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;

import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.ContainerTestUtils;

import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringJUnitConfig(
        ReportGeneratedEventIntegrationTest.TestConfig.class
)
@EmbeddedKafka(
        partitions = 1,
        topics = {
                "report-generated",
                "report-generated.DLT"
        },
        bootstrapServersProperty =
                "spring.kafka.bootstrap-servers"
)
@DirtiesContext
class ReportGeneratedEventIntegrationTest {

    @Configuration
    @EnableKafka
    @Import({
            ReportNotificationKafkaConfig.class,
            ReportGeneratedEventConsumer.class
    })
    static class TestConfig {

        @Bean
        ExecutionCompletionNotificationService
        executionCompletionNotificationService() {

            return mock(
                    ExecutionCompletionNotificationService.class
            );
        }
    }

    @Autowired
    private EmbeddedKafkaBroker broker;

    @Autowired
    private KafkaListenerEndpointRegistry registry;

    @Autowired
    private ExecutionCompletionNotificationService service;

    @BeforeEach
    void setUp() {

        registry.getListenerContainers()
                .forEach(container ->
                        ContainerTestUtils.waitForAssignment(
                                container,
                                1
                        )
                );
    }

    private ReportGeneratedEvent createEvent() {

        return new ReportGeneratedEvent(
                UUID.randomUUID().toString(),
                101L,
                201L,
                1L,
                "Execution_SUMMARY_v1.pdf",
                "SUMMARY",
                "AUTOMATIC",
                301L,
                2048L,
                "2026-12-11T10:00:00"
        );
    }

    private void publishEvent(
            ReportGeneratedEvent event) throws Exception {

        Map<String, Object> properties = Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                broker.getBrokersAsString(),
                ProducerConfig.ACKS_CONFIG,
                "all"
        );

        try (KafkaProducer<String, ReportGeneratedEvent> producer =
                     new KafkaProducer<>(
                             properties,
                             new StringSerializer(),
                             new JacksonJsonSerializer<>()
                     )) {

            producer.send(
                    new ProducerRecord<>(
                            "report-generated",
                            String.valueOf(event.reportId()),
                            event
                    )
            ).get(10, TimeUnit.SECONDS);
        }
    }

    private KafkaConsumer<byte[], byte[]> createDltConsumer() {

        KafkaConsumer<byte[], byte[]> consumer =
                new KafkaConsumer<>(
                        Map.of(
                                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                                broker.getBrokersAsString(),

                                ConsumerConfig.GROUP_ID_CONFIG,
                                UUID.randomUUID().toString(),

                                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG,
                                false,

                                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                                "latest"
                        ),
                        new ByteArrayDeserializer(),
                        new ByteArrayDeserializer()
                );

        TopicPartition partition =
                new TopicPartition(
                        "report-generated.DLT",
                        0
                );

        consumer.assign(List.of(partition));

        long endOffset = consumer.endOffsets(
                List.of(partition)
        ).get(partition);

        consumer.seek(partition, endOffset);

        return consumer;
    }

    private byte[] waitForDltMessage(
            KafkaConsumer<byte[], byte[]> consumer) {

        long deadline =
                System.nanoTime()
                        + TimeUnit.SECONDS.toNanos(45);

        while (System.nanoTime() < deadline) {

            var records = consumer.poll(
                    Duration.ofMillis(500)
            );

            for (var record : records) {

                return record.value();
            }
        }

        fail("Expected dead-letter message was not received");

        return null;
    }

    @Test
    void shouldConsumeValidReportGeneratedEvent()
            throws Exception {

        ReportGeneratedEvent event = createEvent();

        publishEvent(event);

        verify(service, timeout(10000).times(1))
                .processReportGeneratedEvent(event);
    }

    @Test
    void shouldRetryTransientFailureAndEventuallySucceed()
            throws Exception {

        ReportGeneratedEvent event = createEvent();

        doThrow(new IllegalStateException(
                "Temporary service failure"
        ))
                .doNothing()
                .when(service)
                .processReportGeneratedEvent(event);

        publishEvent(event);

        verify(service, timeout(20000).times(2))
                .processReportGeneratedEvent(event);
    }

    @Test
    void shouldSendPersistentFailureToDlt()
            throws Exception {

        ReportGeneratedEvent event = createEvent();

        doThrow(new IllegalStateException(
                "Persistent service failure"
        )).when(service)
                .processReportGeneratedEvent(event);

        try (var consumer = createDltConsumer()) {

            publishEvent(event);

            byte[] payload = waitForDltMessage(consumer);

            assertTrue(
                    new String(
                            payload,
                            StandardCharsets.UTF_8
                    ).contains(event.eventId())
            );

            verify(service, times(4))
                    .processReportGeneratedEvent(event);
        }
    }

    @Test
    void shouldSendInvalidEventToDltWithoutRetry()
            throws Exception {

        ReportGeneratedEvent event = createEvent();

        doThrow(new InvalidNotificationEventException(
                "Invalid event"
        )).when(service)
                .processReportGeneratedEvent(event);

        try (var consumer = createDltConsumer()) {

            publishEvent(event);

            byte[] payload = waitForDltMessage(consumer);

            assertTrue(
                    new String(
                            payload,
                            StandardCharsets.UTF_8
                    ).contains(event.eventId())
            );

            verify(service, times(1))
                    .processReportGeneratedEvent(event);
        }
    }

    @Test
    void shouldPreserveMalformedJsonInDlt()
            throws Exception {

        byte[] malformedJson =
                "{invalid-json".getBytes(
                        StandardCharsets.UTF_8
                );

        try (
                var consumer = createDltConsumer();

                KafkaProducer<String, byte[]> producer =
                        new KafkaProducer<>(
                                Map.of(
                                        ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                                        broker.getBrokersAsString()
                                ),
                                new StringSerializer(),
                                new ByteArraySerializer()
                        )
        ) {

            producer.send(
                    new ProducerRecord<>(
                            "report-generated",
                            "invalid-message",
                            malformedJson
                    )
            ).get(10, TimeUnit.SECONDS);

            byte[] payload = waitForDltMessage(consumer);

            assertArrayEquals(
                    malformedJson,
                    payload
            );
        }
    }

    @Test
    void shouldContinueConsumingAfterDltRecovery()
            throws Exception {

        ReportGeneratedEvent invalidEvent = createEvent();
        ReportGeneratedEvent validEvent = createEvent();

        doThrow(new InvalidNotificationEventException(
                "Invalid event"
        )).when(service)
                .processReportGeneratedEvent(invalidEvent);

        try (var consumer = createDltConsumer()) {

            publishEvent(invalidEvent);

            waitForDltMessage(consumer);

            publishEvent(validEvent);

            verify(service, timeout(10000).times(1))
                    .processReportGeneratedEvent(validEvent);
        }
    }
}