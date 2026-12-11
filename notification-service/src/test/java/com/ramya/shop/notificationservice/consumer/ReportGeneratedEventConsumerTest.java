package com.ramya.shop.notificationservice.consumer;

import com.ramya.shop.notificationservice.event.ReportGeneratedEvent;
import com.ramya.shop.notificationservice.exception.InvalidNotificationEventException;
import com.ramya.shop.notificationservice.service.ExecutionCompletionNotificationService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportGeneratedEventConsumerTest {

    @Mock
    private ExecutionCompletionNotificationService service;

    @InjectMocks
    private ReportGeneratedEventConsumer consumer;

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
    void shouldDelegateEventToNotificationService() {

        ReportGeneratedEvent event = createEvent();

        consumer.consumeReportGeneratedEvent(event);

        verify(service).processReportGeneratedEvent(event);
    }

    @Test
    void shouldDelegateNullEventForValidation() {

        consumer.consumeReportGeneratedEvent(null);

        verify(service).processReportGeneratedEvent(null);
    }

    @Test
    void shouldPropagateRetryableException() {

        ReportGeneratedEvent event = createEvent();

        doThrow(new IllegalStateException(
                "Service unavailable"
        )).when(service)
                .processReportGeneratedEvent(event);

        assertThrows(
                IllegalStateException.class,
                () -> consumer.consumeReportGeneratedEvent(event)
        );
    }

    @Test
    void shouldPropagateNonRetryableException() {

        ReportGeneratedEvent event = createEvent();

        doThrow(new InvalidNotificationEventException(
                "Invalid event"
        )).when(service)
                .processReportGeneratedEvent(event);

        assertThrows(
                InvalidNotificationEventException.class,
                () -> consumer.consumeReportGeneratedEvent(event)
        );
    }
}