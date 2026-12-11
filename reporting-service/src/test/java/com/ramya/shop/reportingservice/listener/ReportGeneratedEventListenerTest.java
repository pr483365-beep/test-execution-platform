package com.ramya.shop.reportingservice.listener;

import com.ramya.shop.reportingservice.event.ReportGeneratedEvent;
import com.ramya.shop.reportingservice.producer.ReportEventProducer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportGeneratedEventListenerTest {

    @Mock
    private ReportEventProducer reportEventProducer;

    @InjectMocks
    private ReportGeneratedEventListener listener;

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
    void shouldDelegateEventToProducer() {

        ReportGeneratedEvent event = createEvent();

        listener.handleReportGeneratedEvent(event);

        verify(reportEventProducer)
                .publishReportGeneratedEvent(event);
    }

    @Test
    void shouldHandleProducerFailure() {

        ReportGeneratedEvent event = createEvent();

        doThrow(new IllegalStateException(
                "Kafka unavailable"
        )).when(reportEventProducer)
                .publishReportGeneratedEvent(event);

        assertDoesNotThrow(() ->
                listener.handleReportGeneratedEvent(event)
        );

        verify(reportEventProducer)
                .publishReportGeneratedEvent(event);
    }

    @Test
    void shouldUseAfterCommitTransactionPhase()
            throws NoSuchMethodException {

        TransactionalEventListener annotation =
                ReportGeneratedEventListener.class
                        .getMethod(
                                "handleReportGeneratedEvent",
                                ReportGeneratedEvent.class
                        )
                        .getAnnotation(
                                TransactionalEventListener.class
                        );

        assertNotNull(annotation);

        assertEquals(
                TransactionPhase.AFTER_COMMIT,
                annotation.phase()
        );

        assertFalse(annotation.fallbackExecution());
    }
}