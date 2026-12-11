package com.ramya.shop.reportingservice.service;

import com.ramya.shop.reportingservice.dto.execution.TestExecutionResponse;
import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.enums.ReportGenerationType;
import com.ramya.shop.reportingservice.enums.ReportStatus;
import com.ramya.shop.reportingservice.enums.ReportType;
import com.ramya.shop.reportingservice.repository.ExecutionReportRepository;
import org.springframework.context.ApplicationEventPublisher;
import com.ramya.shop.reportingservice.event.ReportRegisteredEvent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportRegistrationServiceTest {

    @Mock
    private ExecutionReportRepository executionReportRepository;

    @InjectMocks
    private ReportRegistrationService reportRegistrationService;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    private TestExecutionResponse execution;

    @BeforeEach
    void setUp() {

        execution = new TestExecutionResponse();

        execution.setId(101L);
        execution.setExecutionName("Login Testing");
        execution.setExecutionRevision(1L);
    }

    @Test
    void shouldGenerateDetailedReportName() {

        ExecutionReport report =
                registerNewReport(ReportType.DETAILED, 0);

        assertEquals(
                "Login_Testing_101_DETAILED_v1.pdf",
                report.getReportName()
        );
    }

    @Test
    void shouldGenerateSummaryReportName() {

        ExecutionReport report =
                registerNewReport(ReportType.SUMMARY, 0);

        assertEquals(
                "Login_Testing_101_SUMMARY_v1.pdf",
                report.getReportName()
        );
    }

    @Test
    void shouldSanitizeSpecialCharactersInExecutionName() {

        execution.setExecutionName(
                "Payment / Regression Testing (QA)"
        );

        ExecutionReport report =
                registerNewReport(ReportType.DETAILED, 0);

        assertEquals(
                "Payment_Regression_Testing_QA_101_DETAILED_v1.pdf",
                report.getReportName()
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "@#$%^&*"})
    void shouldUseDefaultNameForInvalidExecutionName(
            String executionName
    ) {

        execution.setExecutionName(executionName);

        ExecutionReport report =
                registerNewReport(ReportType.DETAILED, 0);

        assertEquals(
                "Execution_101_DETAILED_v1.pdf",
                report.getReportName()
        );
    }

    @Test
    void shouldTruncateLongExecutionName() {

        execution.setExecutionName("A".repeat(200));

        ExecutionReport report =
                registerNewReport(ReportType.DETAILED, 0);

        String expectedName =
                "A".repeat(150)
                        + "_101_DETAILED_v1.pdf";

        assertEquals(
                expectedName,
                report.getReportName()
        );

        assertTrue(
                report.getReportName().length() <= 255
        );
    }

    @Test
    void shouldIncludeNextReportVersionInFileName() {

        ExecutionReport report =
                registerNewReport(ReportType.DETAILED, 2);

        assertEquals(3, report.getVersion());

        assertEquals(
                "Login_Testing_101_DETAILED_v3.pdf",
                report.getReportName()
        );
    }

    @Test
    void shouldRegisterNewReportWithPendingStatus() {

        ExecutionReport report =
                registerNewReport(ReportType.DETAILED, 0);

        assertEquals(
                ReportStatus.PENDING,
                report.getStatus()
        );

        assertEquals(101L, report.getExecutionId());
        assertEquals(1L, report.getExecutionRevision());
        assertEquals(1, report.getVersion());
        assertEquals(0, report.getRetryCount());
        assertEquals(10L, report.getRequestedBy());

        assertEquals(
                ReportType.DETAILED,
                report.getReportType()
        );

        assertEquals(
                ReportGenerationType.MANUAL,
                report.getGenerationType()
        );

        verify(executionReportRepository)
                .saveAndFlush(any(ExecutionReport.class));
    }

    @Test
    void shouldRetainFileNameWhenReusingExistingReport() {

        ExecutionReport existingReport =
                new ExecutionReport();

        existingReport.setId(1L);
        existingReport.setStatus(ReportStatus.GENERATED);
        existingReport.setReportName(
                "execution-101-detailed-v1.pdf"
        );

        when(executionReportRepository.findReportForUpdate(
                101L,
                ReportType.DETAILED,
                1L
        )).thenReturn(Optional.of(existingReport));

        ExecutionReport report =
                reportRegistrationService.registerOrReuseReport(
                        execution,
                        ReportType.DETAILED,
                        ReportGenerationType.MANUAL,
                        10L,
                        null
                );

        assertSame(existingReport, report);

        assertEquals(
                "execution-101-detailed-v1.pdf",
                report.getReportName()
        );

        verify(executionReportRepository, never())
                .saveAndFlush(any(ExecutionReport.class));

        verify(executionReportRepository, never())
                .findLatestVersion(any(), any());
    }

    @Test
    void shouldRetainFileNameWhenRetryingFailedReport() {

        ExecutionReport existingReport =
                new ExecutionReport();

        existingReport.setId(1L);
        existingReport.setStatus(ReportStatus.FAILED);
        existingReport.setVersion(1);
        existingReport.setRetryCount(1);
        existingReport.setErrorMessage("Storage failure");

        existingReport.setReportName(
                "Login_Testing_101_DETAILED_v1.pdf"
        );

        when(executionReportRepository.findReportForUpdate(
                101L,
                ReportType.DETAILED,
                1L
        )).thenReturn(Optional.of(existingReport));

        when(executionReportRepository.saveAndFlush(
                any(ExecutionReport.class)
        )).thenAnswer(invocation ->
                invocation.getArgument(0)
        );

        ExecutionReport report =
                reportRegistrationService.registerOrReuseReport(
                        execution,
                        ReportType.DETAILED,
                        ReportGenerationType.MANUAL,
                        10L,
                        null
                );

        assertSame(existingReport, report);

        assertEquals(
                ReportStatus.PENDING,
                report.getStatus()
        );

        assertEquals(0, report.getRetryCount());
        assertEquals(1, report.getVersion());
        assertNull(report.getErrorMessage());

        assertEquals(
                "Login_Testing_101_DETAILED_v1.pdf",
                report.getReportName()
        );

        verify(executionReportRepository)
                .saveAndFlush(existingReport);

        verify(executionReportRepository, never())
                .findLatestVersion(any(), any());
    }

    private ExecutionReport registerNewReport(
            ReportType reportType,
            int latestVersion
    ) {

        when(executionReportRepository.findReportForUpdate(
                execution.getId(),
                reportType,
                execution.getExecutionRevision()
        )).thenReturn(Optional.empty());

        when(executionReportRepository.findLatestVersion(
                execution.getId(),
                reportType
        )).thenReturn(latestVersion);

        when(executionReportRepository.saveAndFlush(
                any(ExecutionReport.class)
        )).thenAnswer(invocation ->
                invocation.getArgument(0)
        );

        return reportRegistrationService.registerOrReuseReport(
                execution,
                reportType,
                ReportGenerationType.MANUAL,
                10L,
                null
        );
    }

    @Test
    void shouldPublishEventForNewReport() {

        when(executionReportRepository.findReportForUpdate(
                101L,
                ReportType.DETAILED,
                1L
        )).thenReturn(Optional.empty());

        when(executionReportRepository.findLatestVersion(
                101L,
                ReportType.DETAILED
        )).thenReturn(0);

        when(executionReportRepository.saveAndFlush(
                any(ExecutionReport.class)
        )).thenAnswer(invocation -> {

            ExecutionReport report =
                    invocation.getArgument(0);

            report.setId(201L);

            return report;
        });

        ExecutionReport report =
                reportRegistrationService.registerOrReuseReport(
                        execution,
                        ReportType.DETAILED,
                        ReportGenerationType.MANUAL,
                        10L,
                        null
                );

        assertEquals(ReportStatus.PENDING, report.getStatus());

        verify(applicationEventPublisher, times(1))
                .publishEvent(new ReportRegisteredEvent(201L));
    }

    private ExecutionReport createExistingReport(
            ReportStatus status) {

        ExecutionReport report = new ExecutionReport();

        report.setId(201L);
        report.setExecutionId(101L);
        report.setExecutionRevision(1L);
        report.setReportType(ReportType.DETAILED);
        report.setGenerationType(ReportGenerationType.MANUAL);
        report.setVersion(1);
        report.setRequestedBy(10L);
        report.setRetryCount(0);
        report.setStatus(status);

        report.setReportName(
                "Login_Testing_101_DETAILED_v1.pdf"
        );

        return report;
    }

    @Test
    void shouldPublishEventForExistingPendingReport() {

        ExecutionReport existingReport =
                createExistingReport(ReportStatus.PENDING);

        when(executionReportRepository.findReportForUpdate(
                101L,
                ReportType.DETAILED,
                1L
        )).thenReturn(Optional.of(existingReport));

        ExecutionReport report =
                reportRegistrationService.registerOrReuseReport(
                        execution,
                        ReportType.DETAILED,
                        ReportGenerationType.MANUAL,
                        10L,
                        null
                );

        assertSame(existingReport, report);

        assertEquals(ReportStatus.PENDING, report.getStatus());

        verify(applicationEventPublisher, times(1))
                .publishEvent(new ReportRegisteredEvent(201L));

        verify(executionReportRepository, never())
                .saveAndFlush(any(ExecutionReport.class));
    }

    @Test
    void shouldNotPublishEventForGeneratingReport() {

        ExecutionReport existingReport =
                createExistingReport(ReportStatus.GENERATING);

        when(executionReportRepository.findReportForUpdate(
                101L,
                ReportType.DETAILED,
                1L
        )).thenReturn(Optional.of(existingReport));

        ExecutionReport report =
                reportRegistrationService.registerOrReuseReport(
                        execution,
                        ReportType.DETAILED,
                        ReportGenerationType.MANUAL,
                        10L,
                        null
                );

        assertSame(existingReport, report);

        assertEquals(
                ReportStatus.GENERATING,
                report.getStatus()
        );

        verifyNoInteractions(applicationEventPublisher);

        verify(executionReportRepository, never())
                .saveAndFlush(any(ExecutionReport.class));
    }

    @Test
    void shouldNotPublishEventForGeneratedReport() {

        ExecutionReport existingReport =
                createExistingReport(ReportStatus.GENERATED);

        when(executionReportRepository.findReportForUpdate(
                101L,
                ReportType.DETAILED,
                1L
        )).thenReturn(Optional.of(existingReport));

        ExecutionReport report =
                reportRegistrationService.registerOrReuseReport(
                        execution,
                        ReportType.DETAILED,
                        ReportGenerationType.MANUAL,
                        10L,
                        null
                );

        assertSame(existingReport, report);

        assertEquals(
                ReportStatus.GENERATED,
                report.getStatus()
        );

        verifyNoInteractions(applicationEventPublisher);

        verify(executionReportRepository, never())
                .saveAndFlush(any(ExecutionReport.class));
    }

    private TestExecutionResponse createRetryExecution() {

        TestExecutionResponse execution =
                new TestExecutionResponse();

        execution.setId(101L);
        execution.setExecutionRevision(1L);
        execution.setExecutionName("Regression Execution");
        execution.setStatus("PASSED");

        return execution;
    }


    private void mockExistingRetryReport(ExecutionReport report) {

        when(executionReportRepository.findReportForUpdate(
                101L,
                ReportType.DETAILED,
                1L
        )).thenReturn(Optional.of(report));
    }

    @Test
    void shouldResetRetryBudgetForManualRetry() {

        ExecutionReport report =
                createExistingReport(ReportStatus.FAILED);

        report.setRetryCount(3);
        report.setErrorMessage("Automatic retries exhausted");
        report.setNextRetryAt(
                LocalDateTime.now(ZoneOffset.UTC).plusSeconds(30)
        );

        mockExistingRetryReport(report);

        when(executionReportRepository.saveAndFlush(report))
                .thenReturn(report);

        ExecutionReport result =
                reportRegistrationService.registerOrReuseReport(
                        createRetryExecution(),
                        ReportType.DETAILED,
                        ReportGenerationType.MANUAL,
                        10L,
                        null
                );

        assertAll(
                () -> assertEquals(
                        ReportStatus.PENDING, result.getStatus()
                ),
                () -> assertEquals(0, result.getRetryCount()),
                () -> assertNull(result.getNextRetryAt()),
                () -> assertNull(result.getErrorMessage()),
                () -> assertEquals(report.getId(), result.getId()),
                () -> assertEquals(1, result.getVersion())
        );

        verify(applicationEventPublisher)
                .publishEvent(new ReportRegisteredEvent(report.getId()));
    }


    @Test
    void shouldNotRestartFailedReportForAutomaticRequest() {

        ExecutionReport report =
                createExistingReport(ReportStatus.FAILED);

        report.setRetryCount(3);
        report.setErrorMessage("Automatic retries exhausted");

        mockExistingRetryReport(report);

        ExecutionReport result =
                reportRegistrationService.registerOrReuseReport(
                        createRetryExecution(),
                        ReportType.DETAILED,
                        ReportGenerationType.AUTOMATIC,
                        10L,
                        "duplicate-event-id"
                );

        assertEquals(ReportStatus.FAILED, result.getStatus());
        assertEquals(3, result.getRetryCount());

        assertEquals(
                "Automatic retries exhausted",
                result.getErrorMessage()
        );

        verify(executionReportRepository, never())
                .saveAndFlush(any(ExecutionReport.class));

        verifyNoInteractions(applicationEventPublisher);
    }


    @Test
    void shouldAllowManualRetryForOriginallyAutomaticReport() {

        ExecutionReport report =
                createExistingReport(ReportStatus.FAILED);

        report.setGenerationType(ReportGenerationType.AUTOMATIC);
        report.setSourceEventId("original-event-id");
        report.setRetryCount(3);

        mockExistingRetryReport(report);

        when(executionReportRepository.saveAndFlush(report))
                .thenReturn(report);

        ExecutionReport result =
                reportRegistrationService.registerOrReuseReport(
                        createRetryExecution(),
                        ReportType.DETAILED,
                        ReportGenerationType.MANUAL,
                        20L,
                        null
                );

        assertEquals(ReportStatus.PENDING, result.getStatus());
        assertEquals(0, result.getRetryCount());

        assertEquals(
                ReportGenerationType.AUTOMATIC,
                result.getGenerationType()
        );

        assertEquals(
                "original-event-id",
                result.getSourceEventId()
        );

        verify(applicationEventPublisher)
                .publishEvent(new ReportRegisteredEvent(report.getId()));
    }


    @Test
    void shouldPreserveDelayedPendingReportForManualRequest() {

        ExecutionReport report =
                createExistingReport(ReportStatus.PENDING);

        LocalDateTime nextRetryAt =
                LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5);

        report.setRetryCount(1);
        report.setNextRetryAt(nextRetryAt);

        mockExistingRetryReport(report);

        ExecutionReport result =
                reportRegistrationService.registerOrReuseReport(
                        createRetryExecution(),
                        ReportType.DETAILED,
                        ReportGenerationType.MANUAL,
                        10L,
                        null
                );

        assertEquals(ReportStatus.PENDING, result.getStatus());
        assertEquals(1, result.getRetryCount());
        assertEquals(nextRetryAt, result.getNextRetryAt());

        verify(executionReportRepository, never())
                .saveAndFlush(any(ExecutionReport.class));

        verifyNoInteractions(applicationEventPublisher);
    }


    @Test
    void shouldPreserveDelayedPendingReportForAutomaticRequest() {

        ExecutionReport report =
                createExistingReport(ReportStatus.PENDING);

        LocalDateTime nextRetryAt =
                LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5);

        report.setRetryCount(2);
        report.setNextRetryAt(nextRetryAt);

        mockExistingRetryReport(report);

        ExecutionReport result =
                reportRegistrationService.registerOrReuseReport(
                        createRetryExecution(),
                        ReportType.DETAILED,
                        ReportGenerationType.AUTOMATIC,
                        10L,
                        "duplicate-event-id"
                );

        assertEquals(ReportStatus.PENDING, result.getStatus());
        assertEquals(2, result.getRetryCount());
        assertEquals(nextRetryAt, result.getNextRetryAt());

        verify(executionReportRepository, never())
                .saveAndFlush(any(ExecutionReport.class));

        verifyNoInteractions(applicationEventPublisher);
    }


    @Test
    void shouldPublishEventForEligiblePendingRetry() {

        ExecutionReport report =
                createExistingReport(ReportStatus.PENDING);

        report.setRetryCount(1);

        report.setNextRetryAt(
                LocalDateTime.now(ZoneOffset.UTC).minusSeconds(10)
        );

        mockExistingRetryReport(report);

        ExecutionReport result =
                reportRegistrationService.registerOrReuseReport(
                        createRetryExecution(),
                        ReportType.DETAILED,
                        ReportGenerationType.MANUAL,
                        10L,
                        null
                );

        assertEquals(ReportStatus.PENDING, result.getStatus());
        assertEquals(1, result.getRetryCount());

        verify(applicationEventPublisher)
                .publishEvent(new ReportRegisteredEvent(report.getId()));

        verify(executionReportRepository, never())
                .saveAndFlush(any(ExecutionReport.class));
    }


    @Test
    void shouldClearPreviousGenerationMetadataDuringManualRetry() {

        ExecutionReport report =
                createExistingReport(ReportStatus.FAILED);

        report.setRetryCount(3);
        report.setErrorMessage("Previous failure");
        report.setClaimToken(UUID.randomUUID().toString());

        report.setLeaseExpiresAt(
                LocalDateTime.now(ZoneOffset.UTC).minusSeconds(10)
        );

        report.setGenerationStartedAt(
                LocalDateTime.now(ZoneOffset.UTC).minusMinutes(5)
        );

        report.setNextRetryAt(
                LocalDateTime.now(ZoneOffset.UTC).plusSeconds(30)
        );

        report.setS3ObjectKey("old-report.pdf");
        report.setFileSize(1024L);

        report.setGeneratedAt(
                LocalDateTime.now(ZoneOffset.UTC).minusMinutes(2)
        );

        mockExistingRetryReport(report);

        when(executionReportRepository.saveAndFlush(report))
                .thenReturn(report);

        ExecutionReport result =
                reportRegistrationService.registerOrReuseReport(
                        createRetryExecution(),
                        ReportType.DETAILED,
                        ReportGenerationType.MANUAL,
                        10L,
                        null
                );

        assertAll(
                () -> assertEquals(
                        ReportStatus.PENDING, result.getStatus()
                ),
                () -> assertEquals(0, result.getRetryCount()),
                () -> assertNull(result.getErrorMessage()),
                () -> assertNull(result.getClaimToken()),
                () -> assertNull(result.getLeaseExpiresAt()),
                () -> assertNull(result.getGenerationStartedAt()),
                () -> assertNull(result.getNextRetryAt()),
                () -> assertNull(result.getS3ObjectKey()),
                () -> assertNull(result.getFileSize()),
                () -> assertNull(result.getGeneratedAt())
        );

        verify(executionReportRepository).saveAndFlush(report);
    }


    @Test
    void shouldPreserveReportIdentityDuringManualRetry() {

        ExecutionReport report =
                createExistingReport(ReportStatus.FAILED);

        report.setRetryCount(3);
        report.setVersion(2);
        report.setRequestedBy(10L);

        Long originalId = report.getId();
        Long originalExecutionId = report.getExecutionId();
        Long originalRevision = report.getExecutionRevision();

        String originalName = report.getReportName();

        mockExistingRetryReport(report);

        when(executionReportRepository.saveAndFlush(report))
                .thenReturn(report);

        ExecutionReport result =
                reportRegistrationService.registerOrReuseReport(
                        createRetryExecution(),
                        ReportType.DETAILED,
                        ReportGenerationType.MANUAL,
                        20L,
                        null
                );

        assertAll(
                () -> assertEquals(originalId, result.getId()),
                () -> assertEquals(
                        originalExecutionId, result.getExecutionId()
                ),
                () -> assertEquals(
                        originalRevision, result.getExecutionRevision()
                ),
                () -> assertEquals(originalName, result.getReportName()),
                () -> assertEquals(2, result.getVersion()),
                () -> assertEquals(10L, result.getRequestedBy()),
                () -> assertEquals(0, result.getRetryCount())
        );
    }

}