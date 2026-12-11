package com.ramya.shop.notificationservice.service;

import com.ramya.shop.notificationservice.dto.RenderedEmailTemplate;
import com.ramya.shop.notificationservice.event.ExecutionStartedEvent;

import jakarta.mail.MessagingException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private EmailTemplateRenderer emailTemplateRenderer;

    @Mock
    private EmailService emailService;

    @InjectMocks
    private NotificationService notificationService;

    private ExecutionStartedEvent createEvent() {

        ExecutionStartedEvent event =
                mock(ExecutionStartedEvent.class);

        when(event.getUserName()).thenReturn("Tester");
        when(event.getExecutionId()).thenReturn(201L);
        when(event.getExecutionName()).thenReturn("Login Test");
        when(event.getEnvironment()).thenReturn("QA");
        when(event.getTotalTestCases()).thenReturn(5);
        when(event.getStatus()).thenReturn("IN_PROGRESS");

        when(event.getEmail())
                .thenReturn("tester@example.com");

        return event;
    }

    private Map<String, String> expectedPlaceholders() {

        return Map.of(
                "userName", "Tester",
                "executionId", "201",
                "executionName", "Login Test",
                "environment", "QA",
                "totalTestCases", "5",
                "status", "IN_PROGRESS"
        );
    }

    @Test
    void shouldSendExecutionStartedEmail()
            throws MessagingException {

        ExecutionStartedEvent event = createEvent();

        when(emailTemplateRenderer.renderTemplate(
                "EXECUTION_STARTED",
                expectedPlaceholders()
        )).thenReturn(
                new RenderedEmailTemplate(
                        "Execution Started",
                        "<p>Started</p>"
                )
        );

        notificationService
                .sendExecutionStartedNotification(event);

        verify(emailService).sendEmail(
                "tester@example.com",
                "Execution Started",
                "<p>Started</p>"
        );

        verifyNoMoreInteractions(emailService);
    }

    @Test
    void shouldPropagateEmailSendingFailure()
            throws MessagingException {

        ExecutionStartedEvent event = createEvent();

        when(emailTemplateRenderer.renderTemplate(
                "EXECUTION_STARTED",
                expectedPlaceholders()
        )).thenReturn(
                new RenderedEmailTemplate(
                        "Execution Started",
                        "<p>Started</p>"
                )
        );

        doThrow(new MessagingException("Email failed"))
                .when(emailService).sendEmail(
                        "tester@example.com",
                        "Execution Started",
                        "<p>Started</p>"
                );

        assertThrows(
                MessagingException.class,
                () -> notificationService
                        .sendExecutionStartedNotification(event)
        );
    }
}