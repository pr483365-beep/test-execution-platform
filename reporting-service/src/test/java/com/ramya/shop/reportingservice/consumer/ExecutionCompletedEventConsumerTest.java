package com.ramya.shop.reportingservice.consumer;

import com.ramya.shop.reportingservice.event.ExecutionCompletedEvent;
import com.ramya.shop.reportingservice.exception.InvalidExecutionEventException;
import com.ramya.shop.reportingservice.exception.ServiceUnavailableException;
import com.ramya.shop.reportingservice.service.AutomaticReportRegistrationService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExecutionCompletedEventConsumerTest {

    @Mock
    private AutomaticReportRegistrationService
            automaticReportRegistrationService;

    @InjectMocks
    private ExecutionCompletedEventConsumer consumer;

    @Test
    void shouldDelegateEventToRegistrationService() {

        ExecutionCompletedEvent event =
                new ExecutionCompletedEvent();

        event.setEventId("event-101");
        event.setExecutionId(101L);

        consumer.consumeExecutionCompletedEvent(event);

        verify(automaticReportRegistrationService)
                .processExecutionCompletedEvent(same(event));

        verifyNoMoreInteractions(
                automaticReportRegistrationService
        );
    }

    @Test
    void shouldDelegateNullEventForValidation() {

        consumer.consumeExecutionCompletedEvent(null);

        verify(automaticReportRegistrationService)
                .processExecutionCompletedEvent(isNull());
    }

    @Test
    void shouldPropagateInvalidEventException() {

        ExecutionCompletedEvent event =
                new ExecutionCompletedEvent();

        InvalidExecutionEventException failure =
                new InvalidExecutionEventException(
                        "Invalid event"
                );

        doThrow(failure)
                .when(automaticReportRegistrationService)
                .processExecutionCompletedEvent(event);

        assertSame(
                failure,
                assertThrows(
                        InvalidExecutionEventException.class,
                        () -> consumer.consumeExecutionCompletedEvent(event)
                )
        );
    }

    @Test
    void shouldPropagateRetryableException() {

        ExecutionCompletedEvent event =
                new ExecutionCompletedEvent();

        ServiceUnavailableException failure =
                new ServiceUnavailableException(
                        "Execution service unavailable"
                );

        doThrow(failure)
                .when(automaticReportRegistrationService)
                .processExecutionCompletedEvent(event);

        assertSame(
                failure,
                assertThrows(
                        ServiceUnavailableException.class,
                        () -> consumer.consumeExecutionCompletedEvent(event)
                )
        );
    }

    @Test
    void shouldPropagateUnexpectedRuntimeException() {

        ExecutionCompletedEvent event =
                new ExecutionCompletedEvent();

        RuntimeException failure =
                new RuntimeException("Unexpected failure");

        doThrow(failure)
                .when(automaticReportRegistrationService)
                .processExecutionCompletedEvent(event);

        assertSame(
                failure,
                assertThrows(
                        RuntimeException.class,
                        () -> consumer.consumeExecutionCompletedEvent(event)
                )
        );
    }
}