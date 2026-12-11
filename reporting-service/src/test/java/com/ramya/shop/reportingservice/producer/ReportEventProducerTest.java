package com.ramya.shop.reportingservice.producer;

import com.ramya.shop.reportingservice.event.ReportGeneratedEvent;

import org.apache.kafka.clients.producer.RecordMetadata;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportEventProducerTest {

    @Mock
    private KafkaTemplate<Object, Object> kafkaTemplate;

    @Mock
    private SendResult<Object, Object> sendResult;

    @Mock
    private RecordMetadata recordMetadata;

    @InjectMocks
    private ReportEventProducer reportEventProducer;

    private ReportGeneratedEvent createEvent() {

        return new ReportGeneratedEvent(
                "event-101",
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

    @Test
    void shouldPublishEventToCorrectTopic() {

        ReportGeneratedEvent event = createEvent();

        when(sendResult.getRecordMetadata())
                .thenReturn(recordMetadata);

        when(kafkaTemplate.send(
                "report-generated",
                "101",
                event
        )).thenReturn(
                CompletableFuture.completedFuture(sendResult)
        );

        assertDoesNotThrow(() ->
                reportEventProducer
                        .publishReportGeneratedEvent(event)
        );

        verify(kafkaTemplate).send(
                "report-generated",
                "101",
                event
        );

        verify(recordMetadata).partition();
        verify(recordMetadata).offset();
    }

    @Test
    void shouldHandleAsynchronousPublishingFailure() {

        ReportGeneratedEvent event = createEvent();

        CompletableFuture<SendResult<Object, Object>> future =
                CompletableFuture.failedFuture(
                        new IllegalStateException(
                                "Kafka unavailable"
                        )
                );

        when(kafkaTemplate.send(
                "report-generated",
                "101",
                event
        )).thenReturn(future);

        assertDoesNotThrow(() ->
                reportEventProducer
                        .publishReportGeneratedEvent(event)
        );

        verify(kafkaTemplate).send(
                "report-generated",
                "101",
                event
        );
    }

    @Test
    void shouldPropagateSynchronousPublishingFailure() {

        ReportGeneratedEvent event = createEvent();

        when(kafkaTemplate.send(
                "report-generated",
                "101",
                event
        )).thenThrow(
                new IllegalStateException(
                        "Kafka unavailable"
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> reportEventProducer
                        .publishReportGeneratedEvent(event)
        );
    }
}