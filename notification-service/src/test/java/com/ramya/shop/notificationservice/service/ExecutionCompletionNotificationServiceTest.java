package com.ramya.shop.notificationservice.service;

import com.ramya.shop.notificationservice.client.ExecutionServiceClient;
import com.ramya.shop.notificationservice.client.ReportingServiceClient;
import com.ramya.shop.notificationservice.client.UserServiceClient;

import com.ramya.shop.notificationservice.dto.ExecutionResponse;
import com.ramya.shop.notificationservice.dto.ExecutionServiceApiResponse;
import com.ramya.shop.notificationservice.dto.RenderedEmailTemplate;
import com.ramya.shop.notificationservice.dto.UserResponse;

import com.ramya.shop.notificationservice.entity.SentNotification;
import com.ramya.shop.notificationservice.event.ReportGeneratedEvent;
import com.ramya.shop.notificationservice.exception.InvalidNotificationEventException;
import com.ramya.shop.notificationservice.repository.SentNotificationRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.MethodSource;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.InOrder;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.MailSendException;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExecutionCompletionNotificationServiceTest {

    @Mock
    private ReportingServiceClient reportingServiceClient;

    @Mock
    private ExecutionServiceClient executionServiceClient;

    @Mock
    private UserServiceClient userServiceClient;

    @Mock
    private EmailService emailService;

    @Mock
    private SentNotificationRepository sentNotificationRepository;

    @Mock
    private EmailTemplateRenderer emailTemplateRenderer;

    @InjectMocks
    private ExecutionCompletionNotificationService service;

    private static final String NOTIFICATION_KEY =
            "EXECUTION_COMPLETED:201:1";

    private static final String REPORT_NAME =
            "Execution_SUMMARY_v1.pdf";

    private static final byte[] PDF_CONTENT =
            "%PDF-test".getBytes(StandardCharsets.UTF_8);

    private ReportGeneratedEvent createEvent() {

        return new ReportGeneratedEvent(
                "event-101",
                101L,
                201L,
                1L,
                REPORT_NAME,
                "SUMMARY",
                "AUTOMATIC",
                301L,
                (long) PDF_CONTENT.length,
                "2026-12-11T10:00:00"
        );
    }

    private ExecutionResponse createExecution(
            String status,
            Long revision) {

        ExecutionResponse execution =
                new ExecutionResponse();

        execution.setId(201L);
        execution.setExecutionRevision(revision);
        execution.setExecutionName("Login Testing");
        execution.setEnvironment("QA");
        execution.setStatus(status);
        execution.setStartedBy(301L);
        execution.setTotalTestCases(5);

        execution.setPassedCount(
                "PASSED".equals(status) ? 5 : 3
        );

        execution.setFailedCount(
                "FAILED".equals(status) ? 2 : 0
        );

        execution.setBlockedCount(
                "COMPLETED_WITH_ISSUES".equals(status) ? 2 : 0
        );

        execution.setCompletedAt("2026-12-11T10:00:00");

        return execution;
    }

    @SuppressWarnings("unchecked")
    private void mockExecutionResponse(
            ExecutionResponse execution) {

        ExecutionServiceApiResponse<ExecutionResponse>
                response = mock(
                ExecutionServiceApiResponse.class
        );

        when(response.getStatus()).thenReturn(200);
        when(response.getData()).thenReturn(execution);

        when(executionServiceClient.getExecutionById(201L))
                .thenReturn(response);
    }

    private UserResponse createUser() {

        UserResponse user = new UserResponse();

        user.setId(301L);
        user.setName("Tester");
        user.setEmail("tester@example.com");

        return user;
    }

    private void mockUntilTemplateRendering(String status) {

        mockExecutionResponse(
                createExecution(status, 1L)
        );

        when(userServiceClient.getUserById(301L))
                .thenReturn(createUser());

        when(emailTemplateRenderer.renderTemplate(
                eq("EXECUTION_COMPLETED"),
                anyMap()
        )).thenReturn(
                new RenderedEmailTemplate(
                        "Execution Completed",
                        "<p>Completed</p>"
                )
        );
    }

    private void mockSuccessfulDownload() {

        when(reportingServiceClient.downloadReport(101L))
                .thenReturn(
                        ResponseEntity.ok()
                                .contentType(
                                        MediaType.APPLICATION_PDF
                                )
                                .body(PDF_CONTENT)
                );
    }

    private void verifyNoEmailOrHistory() {

        verifyNoInteractions(emailService);

        verify(sentNotificationRepository, never())
                .saveAndFlush(any(SentNotification.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "PASSED",
            "FAILED",
            "COMPLETED_WITH_ISSUES"
    })
    void shouldSendCompletionEmailWithPdf(String status) {

        mockUntilTemplateRendering(status);
        mockSuccessfulDownload();

        service.processReportGeneratedEvent(createEvent());

        ArgumentCaptor<SentNotification> captor =
                ArgumentCaptor.forClass(
                        SentNotification.class
                );

        InOrder inOrder = inOrder(
                emailService,
                sentNotificationRepository
        );

        inOrder.verify(emailService)
                .sendEmailWithAttachment(
                        "tester@example.com",
                        "Execution Completed",
                        "<p>Completed</p>",
                        REPORT_NAME,
                        PDF_CONTENT
                );

        inOrder.verify(sentNotificationRepository)
                .saveAndFlush(captor.capture());

        SentNotification notification =
                captor.getValue();

        assertEquals(
                NOTIFICATION_KEY,
                notification.getNotificationKey()
        );

        assertEquals(
                "event-101",
                notification.getEventId()
        );

        assertEquals(101L, notification.getReportId());
        assertEquals(201L, notification.getExecutionId());
        assertEquals(301L, notification.getRecipientId());

        assertEquals(
                "EXECUTION_COMPLETED",
                notification.getNotificationType()
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldPopulateCorrectTemplatePlaceholders() {

        mockUntilTemplateRendering("PASSED");
        mockSuccessfulDownload();

        service.processReportGeneratedEvent(createEvent());

        ArgumentCaptor<Map<String, String>> captor =
                ArgumentCaptor.forClass(Map.class);

        verify(emailTemplateRenderer).renderTemplate(
                eq("EXECUTION_COMPLETED"),
                captor.capture()
        );

        Map<String, String> placeholders =
                captor.getValue();

        assertEquals("Tester", placeholders.get("userName"));
        assertEquals("201", placeholders.get("executionId"));

        assertEquals(
                "Login Testing",
                placeholders.get("executionName")
        );

        assertEquals("QA", placeholders.get("environment"));
        assertEquals("PASSED", placeholders.get("status"));
        assertEquals("5", placeholders.get("totalTestCases"));
        assertEquals("5", placeholders.get("passedCount"));
        assertEquals("0", placeholders.get("failedCount"));
        assertEquals("0", placeholders.get("blockedCount"));

        assertEquals(
                "2026-12-11T10:00:00",
                placeholders.get("completedAt")
        );
    }

    @Test
    void shouldSkipDuplicateNotification() {

        when(sentNotificationRepository
                .existsByNotificationKey(NOTIFICATION_KEY))
                .thenReturn(true);

        service.processReportGeneratedEvent(createEvent());

        verifyNoInteractions(
                executionServiceClient,
                userServiceClient,
                reportingServiceClient,
                emailTemplateRenderer,
                emailService
        );

        verify(sentNotificationRepository, never())
                .saveAndFlush(any(SentNotification.class));
    }

    @Test
    void shouldIgnoreManualReport() {

        ReportGeneratedEvent event =
                new ReportGeneratedEvent(
                        "event-101",
                        101L,
                        201L,
                        1L,
                        REPORT_NAME,
                        "SUMMARY",
                        "MANUAL",
                        301L,
                        (long) PDF_CONTENT.length,
                        "2026-12-11T10:00:00"
                );

        service.processReportGeneratedEvent(event);

        verifyNoInteractions(
                sentNotificationRepository,
                executionServiceClient,
                reportingServiceClient,
                emailService
        );
    }

    @Test
    void shouldIgnoreDetailedReport() {

        ReportGeneratedEvent event =
                new ReportGeneratedEvent(
                        "event-101",
                        101L,
                        201L,
                        1L,
                        "Execution_DETAILED_v1.pdf",
                        "DETAILED",
                        "AUTOMATIC",
                        301L,
                        (long) PDF_CONTENT.length,
                        "2026-12-11T10:00:00"
                );

        service.processReportGeneratedEvent(event);

        verifyNoInteractions(
                sentNotificationRepository,
                executionServiceClient,
                reportingServiceClient,
                emailService
        );
    }

    @Test
    void shouldIgnoreStaleExecutionRevision() {

        mockExecutionResponse(
                createExecution("PASSED", 2L)
        );

        service.processReportGeneratedEvent(createEvent());

        verifyNoInteractions(
                userServiceClient,
                reportingServiceClient,
                emailTemplateRenderer
        );

        verifyNoEmailOrHistory();
    }

    @Test
    void shouldRejectFutureExecutionRevision() {

        mockExecutionResponse(
                createExecution("PASSED", 0L)
        );

        assertThrows(
                IllegalStateException.class,
                () -> service.processReportGeneratedEvent(
                        createEvent()
                )
        );

        verifyNoEmailOrHistory();
    }

    @Test
    void shouldRejectRecipientMismatch() {

        ExecutionResponse execution =
                createExecution("PASSED", 1L);

        execution.setStartedBy(999L);

        mockExecutionResponse(execution);

        assertThrows(
                InvalidNotificationEventException.class,
                () -> service.processReportGeneratedEvent(
                        createEvent()
                )
        );

        verifyNoInteractions(
                userServiceClient,
                reportingServiceClient
        );

        verifyNoEmailOrHistory();
    }

    @Test
    void shouldRejectNullExecutionResponse() {

        when(executionServiceClient.getExecutionById(201L))
                .thenReturn(null);

        assertThrows(
                IllegalStateException.class,
                () -> service.processReportGeneratedEvent(
                        createEvent()
                )
        );

        verifyNoEmailOrHistory();
    }

    @Test
    void shouldRejectExecutionIdMismatch() {

        ExecutionResponse execution =
                createExecution("PASSED", 1L);

        execution.setId(999L);

        mockExecutionResponse(execution);

        assertThrows(
                IllegalStateException.class,
                () -> service.processReportGeneratedEvent(
                        createEvent()
                )
        );

        verifyNoEmailOrHistory();
    }

    @Test
    void shouldRejectNullExecutionRevision() {

        mockExecutionResponse(
                createExecution("PASSED", null)
        );

        assertThrows(
                IllegalStateException.class,
                () -> service.processReportGeneratedEvent(
                        createEvent()
                )
        );

        verifyNoEmailOrHistory();
    }

    @Test
    void shouldRejectMissingUser() {

        mockExecutionResponse(
                createExecution("PASSED", 1L)
        );

        when(userServiceClient.getUserById(301L))
                .thenReturn(null);

        assertThrows(
                IllegalStateException.class,
                () -> service.processReportGeneratedEvent(
                        createEvent()
                )
        );

        verifyNoEmailOrHistory();
    }

    @Test
    void shouldRejectUserIdMismatch() {

        mockExecutionResponse(
                createExecution("PASSED", 1L)
        );

        UserResponse user = createUser();
        user.setId(999L);

        when(userServiceClient.getUserById(301L))
                .thenReturn(user);

        assertThrows(
                IllegalStateException.class,
                () -> service.processReportGeneratedEvent(
                        createEvent()
                )
        );

        verifyNoEmailOrHistory();
    }

    @Test
    void shouldRejectBlankRecipientEmail() {

        mockExecutionResponse(
                createExecution("PASSED", 1L)
        );

        UserResponse user = createUser();
        user.setEmail(" ");

        when(userServiceClient.getUserById(301L))
                .thenReturn(user);

        assertThrows(
                IllegalStateException.class,
                () -> service.processReportGeneratedEvent(
                        createEvent()
                )
        );

        verifyNoEmailOrHistory();
    }

    @Test
    void shouldRejectEmptyPdfResponse() {

        mockUntilTemplateRendering("PASSED");

        when(reportingServiceClient.downloadReport(101L))
                .thenReturn(
                        ResponseEntity.ok()
                                .contentType(
                                        MediaType.APPLICATION_PDF
                                )
                                .body(new byte[0])
                );

        assertThrows(
                IllegalStateException.class,
                () -> service.processReportGeneratedEvent(
                        createEvent()
                )
        );

        verifyNoEmailOrHistory();
    }

    @Test
    void shouldRejectNonPdfContentType() {

        mockUntilTemplateRendering("PASSED");

        when(reportingServiceClient.downloadReport(101L))
                .thenReturn(
                        ResponseEntity.ok()
                                .contentType(
                                        MediaType.TEXT_PLAIN
                                )
                                .body(PDF_CONTENT)
                );

        assertThrows(
                IllegalStateException.class,
                () -> service.processReportGeneratedEvent(
                        createEvent()
                )
        );

        verifyNoEmailOrHistory();
    }

    @Test
    void shouldRejectPdfSizeMismatch() {

        mockUntilTemplateRendering("PASSED");

        when(reportingServiceClient.downloadReport(101L))
                .thenReturn(
                        ResponseEntity.ok()
                                .contentType(
                                        MediaType.APPLICATION_PDF
                                )
                                .body(new byte[100])
                );

        assertThrows(
                IllegalStateException.class,
                () -> service.processReportGeneratedEvent(
                        createEvent()
                )
        );

        verifyNoEmailOrHistory();
    }

    @Test
    void shouldRejectOversizedDownloadedPdf() {

        mockUntilTemplateRendering("PASSED");

        when(reportingServiceClient.downloadReport(101L))
                .thenReturn(
                        ResponseEntity.ok()
                                .contentType(
                                        MediaType.APPLICATION_PDF
                                )
                                .body(
                                        new byte[
                                                10 * 1024 * 1024 + 1
                                                ]
                                )
                );

        assertThrows(
                InvalidNotificationEventException.class,
                () -> service.processReportGeneratedEvent(
                        createEvent()
                )
        );

        verifyNoEmailOrHistory();
    }

    @Test
    void shouldPropagateReportDownloadFailure() {

        mockUntilTemplateRendering("PASSED");

        when(reportingServiceClient.downloadReport(101L))
                .thenThrow(
                        new IllegalStateException(
                                "Reporting-service unavailable"
                        )
                );

        assertThrows(
                IllegalStateException.class,
                () -> service.processReportGeneratedEvent(
                        createEvent()
                )
        );

        verifyNoEmailOrHistory();
    }

    @Test
    void shouldNotSaveHistoryWhenSmtpFails() {

        mockUntilTemplateRendering("PASSED");
        mockSuccessfulDownload();

        doThrow(new MailSendException("SMTP unavailable"))
                .when(emailService)
                .sendEmailWithAttachment(
                        anyString(),
                        anyString(),
                        anyString(),
                        anyString(),
                        any(byte[].class)
                );

        assertThrows(
                MailSendException.class,
                () -> service.processReportGeneratedEvent(
                        createEvent()
                )
        );

        verify(sentNotificationRepository, never())
                .saveAndFlush(any(SentNotification.class));
    }

    @Test
    void shouldPropagateHistoryPersistenceFailure() {

        mockUntilTemplateRendering("PASSED");
        mockSuccessfulDownload();

        when(sentNotificationRepository.saveAndFlush(
                any(SentNotification.class)
        )).thenThrow(
                new IllegalStateException(
                        "Database unavailable"
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> service.processReportGeneratedEvent(
                        createEvent()
                )
        );

        verify(emailService).sendEmailWithAttachment(
                "tester@example.com",
                "Execution Completed",
                "<p>Completed</p>",
                REPORT_NAME,
                PDF_CONTENT
        );
    }

    @Test
    void shouldRejectNullEvent() {

        assertThrows(
                InvalidNotificationEventException.class,
                () -> service.processReportGeneratedEvent(null)
        );

        verifyNoInteractions(
                sentNotificationRepository,
                executionServiceClient,
                emailService
        );
    }

    static Stream<ReportGeneratedEvent> invalidEvents() {

        return Stream.of(

                invalidEvent(
                        "", 101L, 201L, 1L,
                        301L, REPORT_NAME, 100L
                ),

                invalidEvent(
                        "event", null, 201L, 1L,
                        301L, REPORT_NAME, 100L
                ),

                invalidEvent(
                        "event", 0L, 201L, 1L,
                        301L, REPORT_NAME, 100L
                ),

                invalidEvent(
                        "event", 101L, null, 1L,
                        301L, REPORT_NAME, 100L
                ),

                invalidEvent(
                        "event", 101L, -1L, 1L,
                        301L, REPORT_NAME, 100L
                ),

                invalidEvent(
                        "event", 101L, 201L, null,
                        301L, REPORT_NAME, 100L
                ),

                invalidEvent(
                        "event", 101L, 201L, 0L,
                        301L, REPORT_NAME, 100L
                ),

                invalidEvent(
                        "event", 101L, 201L, 1L,
                        null, REPORT_NAME, 100L
                ),

                invalidEvent(
                        "event", 101L, 201L, 1L,
                        0L, REPORT_NAME, 100L
                ),

                invalidEvent(
                        "event", 101L, 201L, 1L,
                        301L, "../report.pdf", 100L
                ),

                invalidEvent(
                        "event", 101L, 201L, 1L,
                        301L, "report.exe", 100L
                ),

                invalidEvent(
                        "event", 101L, 201L, 1L,
                        301L, REPORT_NAME, null
                ),

                invalidEvent(
                        "event", 101L, 201L, 1L,
                        301L, REPORT_NAME, 0L
                ),

                invalidEvent(
                        "event", 101L, 201L, 1L,
                        301L, REPORT_NAME,
                        10 * 1024 * 1024L + 1
                )
        );
    }

    private static ReportGeneratedEvent invalidEvent(
            String eventId,
            Long reportId,
            Long executionId,
            Long revision,
            Long requestedBy,
            String reportName,
            Long fileSize) {

        return new ReportGeneratedEvent(
                eventId,
                reportId,
                executionId,
                revision,
                reportName,
                "SUMMARY",
                "AUTOMATIC",
                requestedBy,
                fileSize,
                "2026-12-11T10:00:00"
        );
    }

    @ParameterizedTest
    @MethodSource("invalidEvents")
    void shouldRejectInvalidEvent(
            ReportGeneratedEvent event) {

        assertThrows(
                InvalidNotificationEventException.class,
                () -> service.processReportGeneratedEvent(
                        event
                )
        );

        verifyNoInteractions(
                sentNotificationRepository,
                executionServiceClient,
                userServiceClient,
                reportingServiceClient,
                emailService
        );
    }
}