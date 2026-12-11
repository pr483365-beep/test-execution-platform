package com.ramya.shop.reportingservice.retry;

import com.ramya.shop.reportingservice.dto.execution.TestExecutionDetailsResponse;
import com.ramya.shop.reportingservice.dto.execution.TestExecutionResponse;
import com.ramya.shop.reportingservice.dto.execution.TestExecutionResultDetailsResponse;
import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.enums.ReportFailureType;
import com.ramya.shop.reportingservice.enums.ReportRetryResult;
import com.ramya.shop.reportingservice.enums.ReportStatus;
import com.ramya.shop.reportingservice.enums.ReportType;
import com.ramya.shop.reportingservice.exception.InvalidExecutionStateException;
import com.ramya.shop.reportingservice.exception.ReportGenerationException;
import com.ramya.shop.reportingservice.exception.ReportStorageException;
import com.ramya.shop.reportingservice.heartbeat.ReportHeartbeatService;
import com.ramya.shop.reportingservice.service.ExecutionDataService;
import com.ramya.shop.reportingservice.service.ReportGenerationProcessor;
import com.ramya.shop.reportingservice.service.ReportStatusService;
import com.ramya.shop.reportingservice.service.pdf.PdfGenerationService;
import com.ramya.shop.reportingservice.service.storage.S3ObjectKeyGenerator;
import com.ramya.shop.reportingservice.service.storage.S3StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import org.mockito.InOrder;
import java.util.concurrent.RejectedExecutionException;

@ExtendWith(MockitoExtension.class)
class ReportGenerationProcessorTest {

    @Mock
    private ReportHeartbeatService reportHeartbeatService;

    @Mock
    private ReportHeartbeatService.HeartbeatHandle heartbeatHandle;

    @Mock
    private ReportStatusService reportStatusService;

    @Mock
    private ExecutionDataService executionDataService;

    @Mock
    private PdfGenerationService pdfGenerationService;

    @Mock
    private S3ObjectKeyGenerator s3ObjectKeyGenerator;

    @Mock
    private S3StorageService s3StorageService;

    @Mock
    private ReportFailureClassifier reportFailureClassifier;

    @InjectMocks
    private ReportGenerationProcessor reportGenerationProcessor;

    private static final Long REPORT_ID = 101L;
    private static final Long EXECUTION_ID = 201L;

    private static final String OBJECT_KEY =
            "executions/201/summary/report-v1/test.pdf";

    private String claimToken;

    private ExecutionReport report;

    private TestExecutionResponse execution;

    private byte[] pdfBytes;


    @BeforeEach
    void setUp() {

        claimToken = UUID.randomUUID().toString();

        report = new ExecutionReport();

        report.setId(REPORT_ID);
        report.setExecutionId(EXECUTION_ID);
        report.setExecutionRevision(1L);
        report.setReportType(ReportType.SUMMARY);
        report.setStatus(ReportStatus.GENERATING);
        report.setVersion(1);
        report.setClaimToken(claimToken);
        report.setRetryCount(0);

        execution = new TestExecutionResponse();

        execution.setId(EXECUTION_ID);
        execution.setExecutionRevision(1L);
        execution.setStatus("PASSED");

        pdfBytes = new byte[]{1, 2, 3, 4, 5};
    }


    // =========================
    // Helper methods
    // =========================

    private void mockSuccessfulClaim() {

        when(reportStatusService.claimReport(REPORT_ID))
                .thenReturn(Optional.of(claimToken));

        when(reportHeartbeatService.startHeartbeat(
                REPORT_ID,
                claimToken
        )).thenReturn(heartbeatHandle);
    }


    private void mockSuccessfulOwnership() {

        mockSuccessfulClaim();

        when(reportStatusService.getOwnedReport(
                REPORT_ID, claimToken
        )).thenReturn(Optional.of(report));
    }


    private void mockSummaryGeneration() {

        mockSuccessfulOwnership();

        when(executionDataService.getExecutionMetadata(EXECUTION_ID))
                .thenReturn(execution);

        when(pdfGenerationService.generateReport(
                eq(execution),
                eq(report),
                eq(List.of())
        )).thenReturn(pdfBytes);

        when(s3ObjectKeyGenerator.generateAttemptObjectKey(
                report, claimToken
        )).thenReturn(OBJECT_KEY);
    }


    private void mockGenerationFailure(
            RuntimeException exception,
            ReportFailureType failureType
    ) {

        mockSuccessfulOwnership();

        when(executionDataService.getExecutionMetadata(EXECUTION_ID))
                .thenThrow(exception);

        when(reportFailureClassifier.classify(exception))
                .thenReturn(failureType);
    }


    // =========================
    // Successful generation
    // =========================

    @Test
    void shouldGenerateAndStoreSummaryReportSuccessfully() {

        mockSummaryGeneration();

        when(reportStatusService.markReportGenerated(
                REPORT_ID,
                claimToken,
                OBJECT_KEY,
                (long) pdfBytes.length
        )).thenReturn(true);

        reportGenerationProcessor.processReport(REPORT_ID);

        verify(executionDataService)
                .validateReportEligibility(execution);

        verify(executionDataService)
                .validateExecutionRevision(1L, execution);

        verify(pdfGenerationService)
                .generateReport(execution, report, List.of());

        verify(s3StorageService)
                .uploadReport(OBJECT_KEY, pdfBytes);

        verify(reportStatusService)
                .markReportGenerated(
                        REPORT_ID,
                        claimToken,
                        OBJECT_KEY,
                        (long) pdfBytes.length
                );

        verifyNoInteractions(reportFailureClassifier);
    }


    @Test
    void shouldGenerateDetailedReportSuccessfully() {

        report.setReportType(ReportType.DETAILED);

        mockSuccessfulOwnership();

        TestExecutionResultDetailsResponse caseResult =
                new TestExecutionResultDetailsResponse();

        List<TestExecutionResultDetailsResponse> results =
                List.of(caseResult);

        TestExecutionDetailsResponse details =
                new TestExecutionDetailsResponse();

        details.setExecution(execution);
        details.setTestCaseResults(results);

        when(executionDataService.getExecutionDetails(EXECUTION_ID))
                .thenReturn(details);

        when(pdfGenerationService.generateReport(
                execution, report, results
        )).thenReturn(pdfBytes);

        when(s3ObjectKeyGenerator.generateAttemptObjectKey(
                report, claimToken
        )).thenReturn(OBJECT_KEY);

        when(reportStatusService.markReportGenerated(
                REPORT_ID,
                claimToken,
                OBJECT_KEY,
                (long) pdfBytes.length
        )).thenReturn(true);

        reportGenerationProcessor.processReport(REPORT_ID);

        verify(executionDataService)
                .getExecutionDetails(EXECUTION_ID);

        verify(executionDataService, never())
                .getExecutionMetadata(anyLong());

        verify(pdfGenerationService)
                .generateReport(execution, report, results);

        verify(s3StorageService)
                .uploadReport(OBJECT_KEY, pdfBytes);

        verify(reportStatusService)
                .markReportGenerated(
                        REPORT_ID,
                        claimToken,
                        OBJECT_KEY,
                        (long) pdfBytes.length
                );

        verifyNoInteractions(reportFailureClassifier);
    }


    // =========================
    // Claim and ownership tests
    // =========================

    @Test
    void shouldSkipProcessingWhenClaimRejected() {

        verifyNoInteractions(reportHeartbeatService);

        when(reportStatusService.claimReport(REPORT_ID))
                .thenReturn(Optional.empty());

        reportGenerationProcessor.processReport(REPORT_ID);

        verify(reportStatusService).claimReport(REPORT_ID);

        verifyNoMoreInteractions(reportStatusService);

        verifyNoInteractions(
                executionDataService,
                pdfGenerationService,
                s3ObjectKeyGenerator,
                s3StorageService,
                reportFailureClassifier
        );
    }


    @Test
    void shouldStopWhenInitialOwnershipValidationFails() {

        mockSuccessfulClaim();

        when(reportStatusService.getOwnedReport(
                REPORT_ID, claimToken
        )).thenReturn(Optional.empty());

        reportGenerationProcessor.processReport(REPORT_ID);

        verifyNoInteractions(
                executionDataService,
                pdfGenerationService,
                s3StorageService,
                reportFailureClassifier
        );
    }


    @Test
    void shouldStopWhenOwnershipLostBeforePdfGeneration() {

        mockSuccessfulClaim();

        when(reportStatusService.getOwnedReport(
                REPORT_ID, claimToken
        )).thenReturn(
                Optional.of(report),
                Optional.empty()
        );

        when(executionDataService.getExecutionMetadata(EXECUTION_ID))
                .thenReturn(execution);

        reportGenerationProcessor.processReport(REPORT_ID);

        verifyNoInteractions(
                pdfGenerationService,
                s3ObjectKeyGenerator,
                s3StorageService
        );

        verify(reportStatusService, never())
                .markReportGenerated(
                        anyLong(), anyString(),
                        anyString(), anyLong()
                );
    }


    @Test
    void shouldStopWhenOwnershipLostBeforeS3Upload() {

        mockSuccessfulClaim();

        when(reportStatusService.getOwnedReport(
                REPORT_ID, claimToken
        )).thenReturn(
                Optional.of(report),
                Optional.of(report),
                Optional.empty()
        );

        when(executionDataService.getExecutionMetadata(EXECUTION_ID))
                .thenReturn(execution);

        when(pdfGenerationService.generateReport(
                execution, report, List.of()
        )).thenReturn(pdfBytes);

        reportGenerationProcessor.processReport(REPORT_ID);

        verify(pdfGenerationService)
                .generateReport(execution, report, List.of());

        verifyNoInteractions(
                s3ObjectKeyGenerator,
                s3StorageService
        );

        verify(reportStatusService, never())
                .markReportGenerated(
                        anyLong(), anyString(),
                        anyString(), anyLong()
                );
    }


    // =========================
    // Transient failure tests
    // =========================

    @Test
    void shouldScheduleRetryForTransientFailure() {

        RuntimeException exception =
                new RuntimeException("Temporary connection failure");

        mockGenerationFailure(
                exception, ReportFailureType.TRANSIENT
        );

        when(reportStatusService.scheduleReportRetry(
                REPORT_ID,
                claimToken,
                "Temporary report generation failure"
        )).thenReturn(ReportRetryResult.SCHEDULED);

        reportGenerationProcessor.processReport(REPORT_ID);

        verify(reportFailureClassifier).classify(exception);

        verify(reportStatusService)
                .scheduleReportRetry(
                        REPORT_ID,
                        claimToken,
                        "Temporary report generation failure"
                );

        verify(reportStatusService, never())
                .markReportFailed(
                        anyLong(), anyString(), anyString()
                );

        verifyNoInteractions(pdfGenerationService, s3StorageService);
    }


    @Test
    void shouldMarkFailedWhenRetryBudgetExhausted() {

        mockGenerationFailure(
                new RuntimeException("Temporary failure"),
                ReportFailureType.TRANSIENT
        );

        when(reportStatusService.scheduleReportRetry(
                REPORT_ID,
                claimToken,
                "Temporary report generation failure"
        )).thenReturn(ReportRetryResult.EXHAUSTED);

        when(reportStatusService.markReportFailed(
                REPORT_ID,
                claimToken,
                "Report generation failed after exhausting automatic retries"
        )).thenReturn(true);

        reportGenerationProcessor.processReport(REPORT_ID);

        verify(reportStatusService)
                .markReportFailed(
                        REPORT_ID,
                        claimToken,
                        "Report generation failed after exhausting automatic retries"
                );
    }


    @ParameterizedTest
    @EnumSource(
            value = ReportRetryResult.class,
            names = {"OWNERSHIP_LOST", "REJECTED"}
    )
    void shouldStopWhenRetrySchedulingNotAccepted(
            ReportRetryResult retryResult
    ) {

        mockGenerationFailure(
                new RuntimeException("Temporary failure"),
                ReportFailureType.TRANSIENT
        );

        when(reportStatusService.scheduleReportRetry(
                REPORT_ID,
                claimToken,
                "Temporary report generation failure"
        )).thenReturn(retryResult);

        reportGenerationProcessor.processReport(REPORT_ID);

        verify(reportStatusService)
                .scheduleReportRetry(
                        REPORT_ID,
                        claimToken,
                        "Temporary report generation failure"
                );

        verify(reportStatusService, never())
                .markReportFailed(
                        anyLong(), anyString(), anyString()
                );
    }


    // =========================
    // Permanent and unknown failures
    // =========================

    @Test
    void shouldMarkFailedImmediatelyForPermanentFailure() {

        mockGenerationFailure(
                new RuntimeException("Non-retryable error"),
                ReportFailureType.PERMANENT
        );

        when(reportStatusService.markReportFailed(
                REPORT_ID,
                claimToken,
                "Report generation failed due to a non-retryable error"
        )).thenReturn(true);

        reportGenerationProcessor.processReport(REPORT_ID);

        verify(reportStatusService)
                .markReportFailed(
                        REPORT_ID,
                        claimToken,
                        "Report generation failed due to a non-retryable error"
                );

        verify(reportStatusService, never())
                .scheduleReportRetry(
                        anyLong(), anyString(), anyString()
                );
    }


    @Test
    void shouldMarkFailedImmediatelyForUnknownFailure() {

        mockGenerationFailure(
                new RuntimeException("Unexpected error"),
                ReportFailureType.UNKNOWN
        );

        when(reportStatusService.markReportFailed(
                REPORT_ID,
                claimToken,
                "Unable to generate execution report"
        )).thenReturn(true);

        reportGenerationProcessor.processReport(REPORT_ID);

        verify(reportStatusService)
                .markReportFailed(
                        REPORT_ID,
                        claimToken,
                        "Unable to generate execution report"
                );

        verify(reportStatusService, never())
                .scheduleReportRetry(
                        anyLong(), anyString(), anyString()
                );
    }


    // =========================
    // Failures during generation
    // =========================

    @Test
    void shouldHandleExecutionRevisionMismatch() {

        mockSuccessfulOwnership();

        when(executionDataService.getExecutionMetadata(EXECUTION_ID))
                .thenReturn(execution);

        InvalidExecutionStateException exception =
                new InvalidExecutionStateException(
                        "Execution revision mismatch"
                );

        doThrow(exception)
                .when(executionDataService)
                .validateExecutionRevision(1L, execution);

        when(reportFailureClassifier.classify(exception))
                .thenReturn(ReportFailureType.PERMANENT);

        reportGenerationProcessor.processReport(REPORT_ID);

        verify(reportStatusService)
                .markReportFailed(
                        REPORT_ID,
                        claimToken,
                        "Report generation failed due to a non-retryable error"
                );

        verifyNoInteractions(pdfGenerationService, s3StorageService);
    }


    @Test
    void shouldScheduleRetryWhenS3UploadFailsTemporarily() {

        mockSummaryGeneration();

        ReportStorageException exception =
                new ReportStorageException("Temporary storage failure");

        doThrow(exception)
                .when(s3StorageService)
                .uploadReport(OBJECT_KEY, pdfBytes);

        when(reportFailureClassifier.classify(exception))
                .thenReturn(ReportFailureType.TRANSIENT);

        when(reportStatusService.scheduleReportRetry(
                REPORT_ID,
                claimToken,
                "Temporary report generation failure"
        )).thenReturn(ReportRetryResult.SCHEDULED);

        reportGenerationProcessor.processReport(REPORT_ID);

        verify(reportStatusService)
                .scheduleReportRetry(
                        REPORT_ID,
                        claimToken,
                        "Temporary report generation failure"
                );

        verify(reportStatusService, never())
                .markReportGenerated(
                        anyLong(), anyString(),
                        anyString(), anyLong()
                );
    }


    @Test
    void shouldMarkFailedWhenPdfGenerationFailsUnexpectedly() {

        mockSuccessfulOwnership();

        when(executionDataService.getExecutionMetadata(EXECUTION_ID))
                .thenReturn(execution);

        ReportGenerationException exception =
                new ReportGenerationException("PDF generation error");

        when(pdfGenerationService.generateReport(
                execution, report, List.of()
        )).thenThrow(exception);

        when(reportFailureClassifier.classify(exception))
                .thenReturn(ReportFailureType.UNKNOWN);

        reportGenerationProcessor.processReport(REPORT_ID);

        verify(reportStatusService)
                .markReportFailed(
                        REPORT_ID,
                        claimToken,
                        "Unable to generate execution report"
                );

        verifyNoInteractions(s3StorageService);
    }


    // =========================
    // Status update failures
    // =========================

    @Test
    void shouldHandleRetrySchedulingExceptionSafely() {

        mockGenerationFailure(
                new RuntimeException("Temporary failure"),
                ReportFailureType.TRANSIENT
        );

        when(reportStatusService.scheduleReportRetry(
                REPORT_ID,
                claimToken,
                "Temporary report generation failure"
        )).thenThrow(
                new RuntimeException("Database unavailable")
        );

        assertDoesNotThrow(() ->
                reportGenerationProcessor.processReport(REPORT_ID)
        );

        verify(reportStatusService, never())
                .markReportFailed(
                        anyLong(), anyString(), anyString()
                );
    }


    @Test
    void shouldHandleFailedStatusUpdateExceptionSafely() {

        mockGenerationFailure(
                new RuntimeException("Permanent failure"),
                ReportFailureType.PERMANENT
        );

        when(reportStatusService.markReportFailed(
                REPORT_ID,
                claimToken,
                "Report generation failed due to a non-retryable error"
        )).thenThrow(
                new RuntimeException("Database unavailable")
        );

        assertDoesNotThrow(() ->
                reportGenerationProcessor.processReport(REPORT_ID)
        );
    }


    @Test
    void shouldStopWhenGeneratedStatusUpdateRejected() {

        mockSummaryGeneration();

        when(reportStatusService.markReportGenerated(
                REPORT_ID,
                claimToken,
                OBJECT_KEY,
                (long) pdfBytes.length
        )).thenReturn(false);

        reportGenerationProcessor.processReport(REPORT_ID);

        verify(s3StorageService)
                .uploadReport(OBJECT_KEY, pdfBytes);

        verify(reportStatusService)
                .markReportGenerated(
                        REPORT_ID,
                        claimToken,
                        OBJECT_KEY,
                        (long) pdfBytes.length
                );

        verify(reportStatusService, never())
                .markReportFailed(
                        anyLong(), anyString(), anyString()
                );

        verifyNoInteractions(reportFailureClassifier);
    }


    @Test
    void shouldHandleRejectedFailedStatusUpdate() {

        mockGenerationFailure(
                new RuntimeException("Permanent failure"),
                ReportFailureType.PERMANENT
        );

        when(reportStatusService.markReportFailed(
                REPORT_ID,
                claimToken,
                "Report generation failed due to a non-retryable error"
        )).thenReturn(false);

        assertDoesNotThrow(() ->
                reportGenerationProcessor.processReport(REPORT_ID)
        );

        verify(reportStatusService)
                .markReportFailed(
                        REPORT_ID,
                        claimToken,
                        "Report generation failed due to a non-retryable error"
                );

        verify(reportStatusService, never())
                .scheduleReportRetry(
                        anyLong(), anyString(), anyString()
                );
    }

    @Test
    void shouldStartHeartbeatAfterSuccessfulClaim() {

        mockSummaryGeneration();

        when(reportStatusService.markReportGenerated(
                REPORT_ID,
                claimToken,
                OBJECT_KEY,
                (long) pdfBytes.length
        )).thenReturn(true);

        reportGenerationProcessor.processReport(REPORT_ID);

        InOrder inOrder = inOrder(
                reportStatusService,
                reportHeartbeatService,
                executionDataService
        );

        inOrder.verify(reportStatusService)
                .claimReport(REPORT_ID);

        inOrder.verify(reportHeartbeatService)
                .startHeartbeat(REPORT_ID, claimToken);

        inOrder.verify(reportStatusService)
                .getOwnedReport(REPORT_ID, claimToken);

        inOrder.verify(executionDataService)
                .getExecutionMetadata(EXECUTION_ID);
    }


    @Test
    void shouldCloseHeartbeatAfterSuccessfulGeneration() {

        mockSummaryGeneration();

        when(reportStatusService.markReportGenerated(
                REPORT_ID,
                claimToken,
                OBJECT_KEY,
                (long) pdfBytes.length
        )).thenReturn(true);

        reportGenerationProcessor.processReport(REPORT_ID);

        InOrder inOrder = inOrder(
                reportStatusService,
                heartbeatHandle
        );

        inOrder.verify(reportStatusService)
                .markReportGenerated(
                        REPORT_ID,
                        claimToken,
                        OBJECT_KEY,
                        (long) pdfBytes.length
                );

        inOrder.verify(heartbeatHandle).close();
    }


    @Test
    void shouldCloseHeartbeatAfterTransientFailureHandling() {

        mockGenerationFailure(
                new RuntimeException("Temporary failure"),
                ReportFailureType.TRANSIENT
        );

        when(reportStatusService.scheduleReportRetry(
                REPORT_ID,
                claimToken,
                "Temporary report generation failure"
        )).thenReturn(ReportRetryResult.SCHEDULED);

        reportGenerationProcessor.processReport(REPORT_ID);

        InOrder inOrder = inOrder(
                reportStatusService,
                heartbeatHandle
        );

        inOrder.verify(reportStatusService)
                .scheduleReportRetry(
                        REPORT_ID,
                        claimToken,
                        "Temporary report generation failure"
                );

        inOrder.verify(heartbeatHandle).close();
    }


    @Test
    void shouldCloseHeartbeatAfterPermanentFailureHandling() {

        mockGenerationFailure(
                new RuntimeException("Permanent failure"),
                ReportFailureType.PERMANENT
        );

        when(reportStatusService.markReportFailed(
                REPORT_ID,
                claimToken,
                "Report generation failed due to a non-retryable error"
        )).thenReturn(true);

        reportGenerationProcessor.processReport(REPORT_ID);

        InOrder inOrder = inOrder(
                reportStatusService,
                heartbeatHandle
        );

        inOrder.verify(reportStatusService)
                .markReportFailed(
                        REPORT_ID,
                        claimToken,
                        "Report generation failed due to a non-retryable error"
                );

        inOrder.verify(heartbeatHandle).close();
    }


    @Test
    void shouldCloseHeartbeatWhenInitialOwnershipLost() {

        mockSuccessfulClaim();

        when(reportStatusService.getOwnedReport(
                REPORT_ID, claimToken
        )).thenReturn(Optional.empty());

        reportGenerationProcessor.processReport(REPORT_ID);

        verify(heartbeatHandle).close();

        verifyNoInteractions(
                executionDataService,
                pdfGenerationService,
                s3StorageService
        );
    }


    @Test
    void shouldCloseHeartbeatWhenFailureHandlingThrowsException() {

        mockGenerationFailure(
                new RuntimeException("Temporary failure"),
                ReportFailureType.TRANSIENT
        );

        when(reportStatusService.scheduleReportRetry(
                REPORT_ID,
                claimToken,
                "Temporary report generation failure"
        )).thenThrow(
                new RuntimeException("Database unavailable")
        );

        assertDoesNotThrow(() ->
                reportGenerationProcessor.processReport(REPORT_ID)
        );

        verify(heartbeatHandle).close();
    }


    @Test
    void shouldNotGenerateReportWhenHeartbeatStartupFails() {

        when(reportStatusService.claimReport(REPORT_ID))
                .thenReturn(Optional.of(claimToken));

        when(reportHeartbeatService.startHeartbeat(
                REPORT_ID, claimToken
        )).thenThrow(
                new RejectedExecutionException(
                        "Heartbeat executor unavailable"
                )
        );

        assertDoesNotThrow(() ->
                reportGenerationProcessor.processReport(REPORT_ID)
        );

        verify(reportStatusService).claimReport(REPORT_ID);

        verifyNoMoreInteractions(reportStatusService);

        verifyNoInteractions(
                executionDataService,
                pdfGenerationService,
                s3StorageService,
                s3ObjectKeyGenerator,
                reportFailureClassifier,
                heartbeatHandle
        );
    }


    @Test
    void shouldCloseHeartbeatWhenOwnershipLostBeforeUpload() {

        mockSuccessfulClaim();

        when(reportStatusService.getOwnedReport(
                REPORT_ID, claimToken
        )).thenReturn(
                Optional.of(report),
                Optional.of(report),
                Optional.empty()
        );

        when(executionDataService.getExecutionMetadata(EXECUTION_ID))
                .thenReturn(execution);

        when(pdfGenerationService.generateReport(
                execution, report, List.of()
        )).thenReturn(pdfBytes);

        reportGenerationProcessor.processReport(REPORT_ID);

        verify(heartbeatHandle).close();

        verifyNoInteractions(
                s3StorageService,
                s3ObjectKeyGenerator
        );
    }
}
