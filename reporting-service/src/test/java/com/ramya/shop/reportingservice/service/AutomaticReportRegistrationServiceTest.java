package com.ramya.shop.reportingservice.service;

import com.ramya.shop.reportingservice.dto.execution.TestExecutionResponse;
import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.enums.ReportGenerationType;
import com.ramya.shop.reportingservice.enums.ReportType;
import com.ramya.shop.reportingservice.event.ExecutionCompletedEvent;
import com.ramya.shop.reportingservice.exception.ExecutionNotFoundException;
import com.ramya.shop.reportingservice.exception.InvalidExecutionEventException;
import com.ramya.shop.reportingservice.exception.InvalidExecutionStateException;
import com.ramya.shop.reportingservice.exception.ServiceUnavailableException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AutomaticReportRegistrationServiceTest {

    @Mock
    private ExecutionDataService executionDataService;

    @Mock
    private ReportRegistrationService reportRegistrationService;

    @InjectMocks
    private AutomaticReportRegistrationService service;

    private ExecutionCompletedEvent event;

    @BeforeEach
    void setUp() {

        event = new ExecutionCompletedEvent();

        event.setEventId("event-101");
        event.setExecutionId(101L);
        event.setExecutionName("Regression Testing");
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
    }

    // --------------------------------------------------
    // Event validation
    // --------------------------------------------------

    @Test
    void shouldRejectNullEvent() {

        assertThrows(
                InvalidExecutionEventException.class,
                () -> service.processExecutionCompletedEvent(null)
        );

        verifyNoInteractions(
                executionDataService,
                reportRegistrationService
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void shouldRejectInvalidEventId(String eventId) {

        event.setEventId(eventId);

        assertInvalidEvent("Event ID is required");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0, -1, -100})
    void shouldRejectInvalidExecutionId(Long executionId) {

        event.setExecutionId(executionId);

        assertInvalidEvent("Invalid execution ID");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0, -1, -100})
    void shouldRejectInvalidExecutionRevision(Long revision) {

        event.setExecutionRevision(revision);

        assertInvalidEvent("Invalid execution revision");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0, -1, -100})
    void shouldRejectInvalidStartedBy(Long startedBy) {

        event.setStartedBy(startedBy);

        assertInvalidEvent(
                "Invalid execution started-by user ID"
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            " ",
            "IN_PROGRESS",
            "ABORTED",
            "UNKNOWN",
            "passed"
    })
    void shouldRejectUnsupportedEventStatus(String status) {

        event.setStatus(status);

        assertInvalidEvent(
                "Unsupported execution completion status"
        );
    }

    // --------------------------------------------------
    // Execution revision validation
    // --------------------------------------------------

    @Test
    void shouldIgnoreStaleExecutionEvent() {

        TestExecutionResponse execution =
                mock(TestExecutionResponse.class);

        when(execution.getExecutionRevision())
                .thenReturn(2L);

        when(executionDataService.getExecutionMetadata(101L))
                .thenReturn(execution);

        service.processExecutionCompletedEvent(event);

        verify(executionDataService)
                .getExecutionMetadata(101L);

        verifyNoMoreInteractions(executionDataService);

        verifyNoInteractions(reportRegistrationService);
    }

    @Test
    void shouldThrowRetryableExceptionWhenEventRevisionIsAhead() {

        event.setExecutionRevision(2L);

        TestExecutionResponse execution =
                mock(TestExecutionResponse.class);

        when(execution.getExecutionRevision())
                .thenReturn(1L);

        when(executionDataService.getExecutionMetadata(101L))
                .thenReturn(execution);

        ServiceUnavailableException exception =
                assertThrows(
                        ServiceUnavailableException.class,
                        () -> service.processExecutionCompletedEvent(event)
                );

        assertTrue(
                exception.getMessage().contains(
                        "Current execution revision is older"
                )
        );

        verifyNoInteractions(reportRegistrationService);
    }

    // --------------------------------------------------
    // Execution status validation
    // --------------------------------------------------

    @Test
    void shouldRejectExecutionStatusMismatch() {

        TestExecutionResponse execution =
                mockExecution(1L, "FAILED");

        assertThrows(
                InvalidExecutionEventException.class,
                () -> service.processExecutionCompletedEvent(event)
        );

        verify(executionDataService)
                .validateExecutionRevision(1L, execution);

        verify(executionDataService)
                .validateReportEligibility(execution);

        verifyNoInteractions(reportRegistrationService);
    }

    @Test
    void shouldRejectAbortedExecutionForAutomaticReporting() {

        mockExecution(1L, "ABORTED");

        InvalidExecutionEventException exception =
                assertThrows(
                        InvalidExecutionEventException.class,
                        () -> service.processExecutionCompletedEvent(event)
                );

        assertTrue(
                exception.getMessage().contains(
                        "Execution is not eligible for automatic"
                )
        );

        verifyNoInteractions(reportRegistrationService);
    }

    @Test
    void shouldPropagateReportEligibilityFailure() {

        TestExecutionResponse execution =
                mock(TestExecutionResponse.class);

        when(execution.getExecutionRevision())
                .thenReturn(1L);

        when(executionDataService.getExecutionMetadata(101L))
                .thenReturn(execution);

        InvalidExecutionStateException failure =
                new InvalidExecutionStateException(
                        "Execution is not reportable"
                );

        doThrow(failure)
                .when(executionDataService)
                .validateReportEligibility(execution);

        assertSame(
                failure,
                assertThrows(
                        InvalidExecutionStateException.class,
                        () -> service.processExecutionCompletedEvent(event)
                )
        );

        verifyNoInteractions(reportRegistrationService);
    }

    @Test
    void shouldPropagateExecutionRevisionValidationFailure() {

        TestExecutionResponse execution =
                mock(TestExecutionResponse.class);

        when(execution.getExecutionRevision())
                .thenReturn(1L);

        when(executionDataService.getExecutionMetadata(101L))
                .thenReturn(execution);

        InvalidExecutionStateException failure =
                new InvalidExecutionStateException(
                        "Execution revision mismatch"
                );

        doThrow(failure)
                .when(executionDataService)
                .validateExecutionRevision(1L, execution);

        assertSame(
                failure,
                assertThrows(
                        InvalidExecutionStateException.class,
                        () -> service.processExecutionCompletedEvent(event)
                )
        );

        verify(executionDataService, never())
                .validateReportEligibility(any());

        verifyNoInteractions(reportRegistrationService);
    }

    // --------------------------------------------------
    // Successful automatic report registration
    // --------------------------------------------------

    @ParameterizedTest
    @ValueSource(strings = {
            "PASSED",
            "FAILED",
            "COMPLETED_WITH_ISSUES"
    })
    void shouldRegisterAutomaticSummaryReport(String status) {

        event.setStatus(status);

        TestExecutionResponse execution =
                mockExecution(1L, status);

        mockReportRegistration(execution);

        assertDoesNotThrow(
                () -> service.processExecutionCompletedEvent(event)
        );

        verify(executionDataService)
                .validateExecutionRevision(1L, execution);

        verify(executionDataService)
                .validateReportEligibility(execution);

        verify(reportRegistrationService)
                .registerOrReuseReport(
                        execution,
                        ReportType.SUMMARY,
                        ReportGenerationType.AUTOMATIC,
                        3L,
                        "event-101"
                );
    }

    @Test
    void shouldPassDuplicateEventsToIdempotentRegistrationService() {

        TestExecutionResponse execution =
                mockExecution(1L, "PASSED");

        mockReportRegistration(execution);

        service.processExecutionCompletedEvent(event);

        service.processExecutionCompletedEvent(event);

        verify(reportRegistrationService, times(2))
                .registerOrReuseReport(
                        execution,
                        ReportType.SUMMARY,
                        ReportGenerationType.AUTOMATIC,
                        3L,
                        "event-101"
                );
    }

    @Test
    void shouldRegisterReportForMatchingHigherRevision() {

        event.setExecutionRevision(5L);

        TestExecutionResponse execution =
                mockExecution(5L, "PASSED");

        mockReportRegistration(execution);

        service.processExecutionCompletedEvent(event);

        verify(executionDataService)
                .validateExecutionRevision(5L, execution);

        verify(reportRegistrationService)
                .registerOrReuseReport(
                        execution,
                        ReportType.SUMMARY,
                        ReportGenerationType.AUTOMATIC,
                        3L,
                        "event-101"
                );
    }

    // --------------------------------------------------
    // External service and database failures
    // --------------------------------------------------

    @Test
    void shouldPropagateExecutionServiceUnavailableException() {

        ServiceUnavailableException failure =
                new ServiceUnavailableException(
                        "Execution service unavailable"
                );

        when(executionDataService.getExecutionMetadata(101L))
                .thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        ServiceUnavailableException.class,
                        () -> service.processExecutionCompletedEvent(event)
                )
        );

        verifyNoInteractions(reportRegistrationService);
    }

    @Test
    void shouldPropagateExecutionNotFoundException() {

        ExecutionNotFoundException failure =
                new ExecutionNotFoundException(
                        "Execution not found"
                );

        when(executionDataService.getExecutionMetadata(101L))
                .thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        ExecutionNotFoundException.class,
                        () -> service.processExecutionCompletedEvent(event)
                )
        );

        verifyNoInteractions(reportRegistrationService);
    }

    @Test
    void shouldPropagateDataIntegrityViolation() {

        TestExecutionResponse execution =
                mockExecution(1L, "PASSED");

        DataIntegrityViolationException failure =
                new DataIntegrityViolationException(
                        "Duplicate report registration"
                );

        when(reportRegistrationService.registerOrReuseReport(
                execution,
                ReportType.SUMMARY,
                ReportGenerationType.AUTOMATIC,
                3L,
                "event-101"
        )).thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        DataIntegrityViolationException.class,
                        () -> service.processExecutionCompletedEvent(event)
                )
        );
    }

    @Test
    void shouldPropagatePessimisticLockingFailure() {

        TestExecutionResponse execution =
                mockExecution(1L, "PASSED");

        PessimisticLockingFailureException failure =
                new PessimisticLockingFailureException(
                        "Unable to acquire database lock"
                );

        when(reportRegistrationService.registerOrReuseReport(
                execution,
                ReportType.SUMMARY,
                ReportGenerationType.AUTOMATIC,
                3L,
                "event-101"
        )).thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        PessimisticLockingFailureException.class,
                        () -> service.processExecutionCompletedEvent(event)
                )
        );
    }

    // --------------------------------------------------
    // Helper methods
    // --------------------------------------------------

    private void assertInvalidEvent(String expectedMessage) {

        InvalidExecutionEventException exception =
                assertThrows(
                        InvalidExecutionEventException.class,
                        () -> service.processExecutionCompletedEvent(event)
                );

        assertTrue(
                exception.getMessage().contains(expectedMessage)
        );

        verifyNoInteractions(
                executionDataService,
                reportRegistrationService
        );
    }

    private TestExecutionResponse mockExecution(
            Long revision,
            String status) {

        TestExecutionResponse execution =
                mock(TestExecutionResponse.class);

        when(execution.getExecutionRevision())
                .thenReturn(revision);

        when(execution.getStatus())
                .thenReturn(status);

        when(executionDataService.getExecutionMetadata(101L))
                .thenReturn(execution);

        return execution;
    }

    private void mockReportRegistration(
            TestExecutionResponse execution) {

        ExecutionReport report =
                mock(ExecutionReport.class);

        when(reportRegistrationService.registerOrReuseReport(
                execution,
                ReportType.SUMMARY,
                ReportGenerationType.AUTOMATIC,
                event.getStartedBy(),
                event.getEventId()
        )).thenReturn(report);
    }
}