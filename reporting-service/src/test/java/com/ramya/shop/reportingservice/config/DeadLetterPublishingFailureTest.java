package com.ramya.shop.reportingservice.config;

import com.ramya.shop.reportingservice.event.ExecutionCompletedEvent;
import com.ramya.shop.reportingservice.exception.InvalidExecutionEventException;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.errors.TimeoutException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.support.SendResult;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DeadLetterPublishingFailureTest {

    private KafkaTemplate<Object, Object> kafkaTemplate;

    private DeadLetterPublishingRecoverer recoverer;

    private ConsumerRecord<Object, Object> consumerRecord;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {

        kafkaTemplate = mock(KafkaTemplate.class);

        ReportKafkaProperties properties =
                new ReportKafkaProperties();

        ReportKafkaConfig config =
                new ReportKafkaConfig(properties);

        recoverer =
                config.deadLetterPublishingRecoverer(
                        kafkaTemplate
                );

        ExecutionCompletedEvent event =
                new ExecutionCompletedEvent();

        event.setEventId("event-101");
        event.setExecutionId(101L);
        event.setExecutionRevision(1L);
        event.setStartedBy(3L);
        event.setStatus("PASSED");

        consumerRecord = new ConsumerRecord<>(
                "execution-completed",
                0,
                10L,
                "101",
                event
        );
    }

    @Test
    void shouldPropagateAsynchronousDltPublishingFailure() {

        CompletableFuture<SendResult<Object, Object>>
                failedFuture =
                CompletableFuture.failedFuture(
                        new TimeoutException(
                                "DLT publishing timed out"
                        )
                );

        when(kafkaTemplate.send(
                any(ProducerRecord.class)
        )).thenReturn(failedFuture);

        assertThrows(
                RuntimeException.class,
                () -> recoverer.accept(
                        consumerRecord,
                        new InvalidExecutionEventException(
                                "Invalid execution event"
                        )
                )
        );

        verify(kafkaTemplate)
                .send(any(ProducerRecord.class));
    }

    @Test
    void shouldPropagateSynchronousDltPublishingFailure() {

        when(kafkaTemplate.send(
                any(ProducerRecord.class)
        )).thenThrow(
                new IllegalStateException(
                        "Kafka producer unavailable"
                )
        );

        assertThrows(
                RuntimeException.class,
                () -> recoverer.accept(
                        consumerRecord,
                        new InvalidExecutionEventException(
                                "Invalid execution event"
                        )
                )
        );

        verify(kafkaTemplate)
                .send(any(ProducerRecord.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldCompleteRecoveryWhenDltPublishingSucceeds() {

        SendResult<Object, Object> sendResult =
                mock(SendResult.class);

        when(kafkaTemplate.send(
                any(ProducerRecord.class)
        )).thenReturn(
                CompletableFuture.completedFuture(
                        sendResult
                )
        );

        assertDoesNotThrow(
                () -> recoverer.accept(
                        consumerRecord,
                        new InvalidExecutionEventException(
                                "Invalid execution event"
                        )
                )
        );

        verify(kafkaTemplate)
                .send(argThat(
                        (ProducerRecord<Object, Object> record) ->
                                record != null
                                        && "execution-completed.DLT"
                                        .equals(record.topic())
                                        && "101".equals(record.key())
                ));
    }
}