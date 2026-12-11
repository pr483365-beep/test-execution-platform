package com.ramya.shop.reportingservice.retry;

import com.ramya.shop.reportingservice.config.ReportWorkerProperties;
import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.enums.ReportRecoveryResult;
import com.ramya.shop.reportingservice.enums.ReportRetryResult;
import com.ramya.shop.reportingservice.enums.ReportStatus;
import com.ramya.shop.reportingservice.repository.ExecutionReportRepository;
import com.ramya.shop.reportingservice.service.ReportStatusService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import com.ramya.shop.reportingservice.enums.ReportGenerationType;
import com.ramya.shop.reportingservice.enums.ReportType;
import com.ramya.shop.reportingservice.event.ReportGeneratedEvent;

import org.springframework.context.ApplicationEventPublisher;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class ReportStatusServiceTest {

    @Mock
    private ExecutionReportRepository executionReportRepository;

    @Mock
    private ReportWorkerProperties workerProperties;

    @Mock
    private RetryBackoffCalculator retryBackoffCalculator;

    @InjectMocks
    private ReportStatusService reportStatusService;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    private ExecutionReport createRetryTestReport(
            int retryCount,
            LocalDateTime leaseExpiresAt
    ) {
        ExecutionReport report = new ExecutionReport();

        report.setId(101L);
        report.setStatus(ReportStatus.GENERATING);
        report.setClaimToken(UUID.randomUUID().toString());
        report.setRetryCount(retryCount);
        report.setLeaseExpiresAt(leaseExpiresAt);

        return report;
    }

    private void mockOwnedReport(ExecutionReport report) {

        when(executionReportRepository
                .findByIdAndStatusAndClaimToken(
                        report.getId(),
                        ReportStatus.GENERATING,
                        report.getClaimToken()
                ))
                .thenReturn(Optional.of(report));
    }

    @Test
    void shouldScheduleAutomaticRetrySuccessfully() {

        ExecutionReport report = createRetryTestReport(
                0,
                LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5)
        );

        LocalDateTime nextRetryAt =
                LocalDateTime.now(ZoneOffset.UTC).plusSeconds(10);

        mockOwnedReport(report);

        when(workerProperties.getMaxRetries()).thenReturn(3);

        when(retryBackoffCalculator.calculateNextRetryAt(
                any(LocalDateTime.class), eq(1)
        )).thenReturn(nextRetryAt);

        when(executionReportRepository.scheduleReportRetry(
                eq(101L),
                eq(ReportStatus.GENERATING),
                eq(ReportStatus.PENDING),
                eq(report.getClaimToken()),
                eq(0),
                eq(3),
                eq(nextRetryAt),
                eq("Temporary failure"),
                any(LocalDateTime.class)
        )).thenReturn(1);

        ReportRetryResult result =
                reportStatusService.scheduleReportRetry(
                        101L,
                        report.getClaimToken(),
                        "Temporary failure"
                );

        assertEquals(ReportRetryResult.SCHEDULED, result);

        verify(retryBackoffCalculator)
                .calculateNextRetryAt(any(LocalDateTime.class), eq(1));
    }


    @Test
    void shouldReturnOwnershipLostWhenReportNotOwned() {

        String claimToken = UUID.randomUUID().toString();

        when(executionReportRepository
                .findByIdAndStatusAndClaimToken(
                        101L,
                        ReportStatus.GENERATING,
                        claimToken
                ))
                .thenReturn(Optional.empty());

        ReportRetryResult result =
                reportStatusService.scheduleReportRetry(
                        101L,
                        claimToken,
                        "Temporary failure"
                );

        assertEquals(ReportRetryResult.OWNERSHIP_LOST, result);

        verifyNoInteractions(retryBackoffCalculator);
    }


    @Test
    void shouldReturnOwnershipLostWhenLeaseExpired() {

        ExecutionReport report = createRetryTestReport(
                0,
                LocalDateTime.now(ZoneOffset.UTC).minusSeconds(10)
        );

        mockOwnedReport(report);

        ReportRetryResult result =
                reportStatusService.scheduleReportRetry(
                        101L,
                        report.getClaimToken(),
                        "Temporary failure"
                );

        assertEquals(ReportRetryResult.OWNERSHIP_LOST, result);

        verifyNoInteractions(retryBackoffCalculator);
    }


    @Test
    void shouldReturnOwnershipLostWhenLeaseIsNull() {

        ExecutionReport report = createRetryTestReport(0, null);

        mockOwnedReport(report);

        ReportRetryResult result =
                reportStatusService.scheduleReportRetry(
                        101L,
                        report.getClaimToken(),
                        "Temporary failure"
                );

        assertEquals(ReportRetryResult.OWNERSHIP_LOST, result);

        verifyNoInteractions(retryBackoffCalculator);
    }


    @Test
    void shouldReturnExhaustedWhenMaximumRetriesReached() {

        ExecutionReport report = createRetryTestReport(
                3,
                LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5)
        );

        mockOwnedReport(report);

        when(workerProperties.getMaxRetries()).thenReturn(3);

        ReportRetryResult result =
                reportStatusService.scheduleReportRetry(
                        101L,
                        report.getClaimToken(),
                        "Temporary failure"
                );

        assertEquals(ReportRetryResult.EXHAUSTED, result);

        verifyNoInteractions(retryBackoffCalculator);
    }


    @Test
    void shouldReturnExhaustedWhenRetriesDisabled() {

        ExecutionReport report = createRetryTestReport(
                0,
                LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5)
        );

        mockOwnedReport(report);

        when(workerProperties.getMaxRetries()).thenReturn(0);

        ReportRetryResult result =
                reportStatusService.scheduleReportRetry(
                        101L,
                        report.getClaimToken(),
                        "Temporary failure"
                );

        assertEquals(ReportRetryResult.EXHAUSTED, result);

        verifyNoInteractions(retryBackoffCalculator);
    }


    @Test
    void shouldReturnRejectedWhenAtomicRetryUpdateFails() {

        ExecutionReport report = createRetryTestReport(
                1,
                LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5)
        );

        LocalDateTime nextRetryAt =
                LocalDateTime.now(ZoneOffset.UTC).plusSeconds(20);

        mockOwnedReport(report);

        when(workerProperties.getMaxRetries()).thenReturn(3);

        when(retryBackoffCalculator.calculateNextRetryAt(
                any(LocalDateTime.class), eq(2)
        )).thenReturn(nextRetryAt);

        when(executionReportRepository.scheduleReportRetry(
                eq(101L),
                eq(ReportStatus.GENERATING),
                eq(ReportStatus.PENDING),
                eq(report.getClaimToken()),
                eq(1),
                eq(3),
                eq(nextRetryAt),
                eq("Temporary failure"),
                any(LocalDateTime.class)
        )).thenReturn(0);

        ReportRetryResult result =
                reportStatusService.scheduleReportRetry(
                        101L,
                        report.getClaimToken(),
                        "Temporary failure"
                );

        assertEquals(ReportRetryResult.REJECTED, result);
    }


    @Test
    void shouldCalculateDelayForThirdRetry() {

        ExecutionReport report = createRetryTestReport(
                2,
                LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5)
        );

        LocalDateTime nextRetryAt =
                LocalDateTime.now(ZoneOffset.UTC).plusSeconds(40);

        mockOwnedReport(report);

        when(workerProperties.getMaxRetries()).thenReturn(3);

        when(retryBackoffCalculator.calculateNextRetryAt(
                any(LocalDateTime.class), eq(3)
        )).thenReturn(nextRetryAt);

        when(executionReportRepository.scheduleReportRetry(
                eq(101L),
                eq(ReportStatus.GENERATING),
                eq(ReportStatus.PENDING),
                eq(report.getClaimToken()),
                eq(2),
                eq(3),
                eq(nextRetryAt),
                eq("Temporary failure"),
                any(LocalDateTime.class)
        )).thenReturn(1);

        assertEquals(
                ReportRetryResult.SCHEDULED,
                reportStatusService.scheduleReportRetry(
                        101L,
                        report.getClaimToken(),
                        "Temporary failure"
                )
        );

        verify(retryBackoffCalculator)
                .calculateNextRetryAt(any(LocalDateTime.class), eq(3));
    }


    @Test
    void shouldSanitizeBlankRetryErrorMessage() {

        ExecutionReport report = createRetryTestReport(
                0,
                LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5)
        );

        LocalDateTime nextRetryAt =
                LocalDateTime.now(ZoneOffset.UTC).plusSeconds(10);

        mockOwnedReport(report);

        when(workerProperties.getMaxRetries()).thenReturn(3);

        when(retryBackoffCalculator.calculateNextRetryAt(
                any(LocalDateTime.class), eq(1)
        )).thenReturn(nextRetryAt);

        when(executionReportRepository.scheduleReportRetry(
                eq(101L),
                eq(ReportStatus.GENERATING),
                eq(ReportStatus.PENDING),
                eq(report.getClaimToken()),
                eq(0),
                eq(3),
                eq(nextRetryAt),
                eq("Report generation failed"),
                any(LocalDateTime.class)
        )).thenReturn(1);

        assertEquals(
                ReportRetryResult.SCHEDULED,
                reportStatusService.scheduleReportRetry(
                        101L,
                        report.getClaimToken(),
                        "   "
                )
        );
    }

    @Test
    void shouldRecoverExpiredReportWithBackoff() {

        ExecutionReport report = createRetryTestReport(
                1,
                LocalDateTime.now(ZoneOffset.UTC).minusSeconds(10)
        );

        LocalDateTime nextRetryAt =
                LocalDateTime.now(ZoneOffset.UTC).plusSeconds(20);

        when(workerProperties.getMaxRetries()).thenReturn(3);

        when(executionReportRepository.findById(101L))
                .thenReturn(Optional.of(report));

        when(retryBackoffCalculator.calculateNextRetryAt(
                any(LocalDateTime.class), eq(2)
        )).thenReturn(nextRetryAt);

        when(executionReportRepository.recoverExpiredReport(
                eq(101L),
                eq(ReportStatus.GENERATING),
                eq(ReportStatus.PENDING),
                any(LocalDateTime.class),
                eq(3),
                eq(1),
                eq(nextRetryAt),
                eq("Report generation lease expired")
        )).thenReturn(1);

        assertEquals(
                ReportRecoveryResult.REQUEUED,
                reportStatusService.recoverExpiredReport(101L)
        );
    }


    @Test
    void shouldFailExpiredReportWhenRetriesExhausted() {

        ExecutionReport report = createRetryTestReport(
                3,
                LocalDateTime.now(ZoneOffset.UTC).minusSeconds(10)
        );

        when(workerProperties.getMaxRetries()).thenReturn(3);

        when(executionReportRepository.findById(101L))
                .thenReturn(Optional.of(report));

        when(executionReportRepository.failExpiredReport(
                eq(101L),
                eq(ReportStatus.GENERATING),
                eq(ReportStatus.FAILED),
                eq("Report generation lease expired and maximum retries reached"),
                any(LocalDateTime.class),
                eq(3)
        )).thenReturn(1);

        assertEquals(
                ReportRecoveryResult.FAILED,
                reportStatusService.recoverExpiredReport(101L)
        );

        verifyNoInteractions(retryBackoffCalculator);
    }


    @Test
    void shouldSkipRecoveryWhenLeaseIsStillValid() {

        ExecutionReport report = createRetryTestReport(
                0,
                LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5)
        );

        when(executionReportRepository.findById(101L))
                .thenReturn(Optional.of(report));

        assertEquals(
                ReportRecoveryResult.SKIPPED,
                reportStatusService.recoverExpiredReport(101L)
        );

        verifyNoInteractions(retryBackoffCalculator);
    }


    @Test
    void shouldSkipRecoveryWhenReportDoesNotExist() {

        when(executionReportRepository.findById(101L))
                .thenReturn(Optional.empty());

        assertEquals(
                ReportRecoveryResult.SKIPPED,
                reportStatusService.recoverExpiredReport(101L)
        );

        verifyNoInteractions(retryBackoffCalculator);
    }


    @Test
    void shouldSkipRecoveryWhenAtomicUpdateRejected() {

        ExecutionReport report = createRetryTestReport(
                0,
                LocalDateTime.now(ZoneOffset.UTC).minusSeconds(10)
        );

        LocalDateTime nextRetryAt =
                LocalDateTime.now(ZoneOffset.UTC).plusSeconds(10);

        when(workerProperties.getMaxRetries()).thenReturn(3);

        when(executionReportRepository.findById(101L))
                .thenReturn(Optional.of(report));

        when(retryBackoffCalculator.calculateNextRetryAt(
                any(LocalDateTime.class), eq(1)
        )).thenReturn(nextRetryAt);

        when(executionReportRepository.recoverExpiredReport(
                eq(101L),
                eq(ReportStatus.GENERATING),
                eq(ReportStatus.PENDING),
                any(LocalDateTime.class),
                eq(3),
                eq(0),
                eq(nextRetryAt),
                eq("Report generation lease expired")
        )).thenReturn(0);

        assertEquals(
                ReportRecoveryResult.SKIPPED,
                reportStatusService.recoverExpiredReport(101L)
        );
    }

    private ExecutionReport createGeneratedReport(
            ReportGenerationType generationType,
            ReportType reportType) {

        ExecutionReport report = new ExecutionReport();

        report.setId(101L);
        report.setExecutionId(201L);
        report.setExecutionRevision(1L);
        report.setReportName("Execution_SUMMARY_v1.pdf");
        report.setStatus(ReportStatus.GENERATED);
        report.setGenerationType(generationType);
        report.setReportType(reportType);
        report.setRequestedBy(301L);
        report.setFileSize(2048L);
        report.setGeneratedAt(
                LocalDateTime.now(ZoneOffset.UTC)
        );

        return report;
    }

    private void mockSuccessfulGeneration() {

        when(executionReportRepository.markReportGenerated(
                eq(101L),
                eq(ReportStatus.GENERATING),
                eq(ReportStatus.GENERATED),
                eq("claim-token"),
                eq("reports/test.pdf"),
                eq(2048L),
                any(LocalDateTime.class)
        )).thenReturn(1);
    }

    @Test
    void shouldPublishEventForAutomaticSummaryReport() {

        mockSuccessfulGeneration();

        ExecutionReport report = createGeneratedReport(
                ReportGenerationType.AUTOMATIC,
                ReportType.SUMMARY
        );

        when(executionReportRepository.findById(101L))
                .thenReturn(Optional.of(report));

        assertTrue(reportStatusService.markReportGenerated(
                101L,
                "claim-token",
                "reports/test.pdf",
                2048L
        ));

        ArgumentCaptor<ReportGeneratedEvent> captor =
                ArgumentCaptor.forClass(
                        ReportGeneratedEvent.class
                );

        verify(applicationEventPublisher)
                .publishEvent(captor.capture());

        ReportGeneratedEvent event = captor.getValue();

        assertNotNull(event.eventId());

        assertDoesNotThrow(() ->
                UUID.fromString(event.eventId()));

        assertEquals(101L, event.reportId());
        assertEquals(201L, event.executionId());
        assertEquals(1L, event.executionRevision());
        assertEquals("SUMMARY", event.reportType());
        assertEquals("AUTOMATIC", event.generationType());
        assertEquals(301L, event.requestedBy());
        assertEquals(2048L, event.fileSize());

        assertEquals(
                report.getReportName(),
                event.reportName()
        );

        assertEquals(
                report.getGeneratedAt().toString(),
                event.generatedAt()
        );
    }

    @Test
    void shouldNotPublishEventForManualSummaryReport() {

        mockSuccessfulGeneration();

        when(executionReportRepository.findById(101L))
                .thenReturn(Optional.of(
                        createGeneratedReport(
                                ReportGenerationType.MANUAL,
                                ReportType.SUMMARY
                        )
                ));

        assertTrue(reportStatusService.markReportGenerated(
                101L,
                "claim-token",
                "reports/test.pdf",
                2048L
        ));

        verifyNoInteractions(applicationEventPublisher);
    }

    @Test
    void shouldNotPublishEventForDetailedReport() {

        mockSuccessfulGeneration();

        when(executionReportRepository.findById(101L))
                .thenReturn(Optional.of(
                        createGeneratedReport(
                                ReportGenerationType.AUTOMATIC,
                                ReportType.DETAILED
                        )
                ));

        assertTrue(reportStatusService.markReportGenerated(
                101L,
                "claim-token",
                "reports/test.pdf",
                2048L
        ));

        verifyNoInteractions(applicationEventPublisher);
    }

    @Test
    void shouldNotPublishEventWhenGenerationUpdateRejected() {

        when(executionReportRepository.markReportGenerated(
                eq(101L),
                eq(ReportStatus.GENERATING),
                eq(ReportStatus.GENERATED),
                eq("claim-token"),
                eq("reports/test.pdf"),
                eq(2048L),
                any(LocalDateTime.class)
        )).thenReturn(0);

        assertFalse(reportStatusService.markReportGenerated(
                101L,
                "claim-token",
                "reports/test.pdf",
                2048L
        ));

        verify(executionReportRepository, never())
                .findById(anyLong());

        verifyNoInteractions(applicationEventPublisher);
    }

    @Test
    void shouldNotPublishEventWhenReportStatusIsNotGenerated() {

        mockSuccessfulGeneration();

        ExecutionReport report = createGeneratedReport(
                ReportGenerationType.AUTOMATIC,
                ReportType.SUMMARY
        );

        report.setStatus(ReportStatus.GENERATING);

        when(executionReportRepository.findById(101L))
                .thenReturn(Optional.of(report));

        assertTrue(reportStatusService.markReportGenerated(
                101L,
                "claim-token",
                "reports/test.pdf",
                2048L
        ));

        verifyNoInteractions(applicationEventPublisher);
    }

    @Test
    void shouldThrowExceptionWhenGeneratedReportNotFound() {

        mockSuccessfulGeneration();

        when(executionReportRepository.findById(101L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalStateException.class,
                () -> reportStatusService.markReportGenerated(
                        101L,
                        "claim-token",
                        "reports/test.pdf",
                        2048L
                )
        );

        verifyNoInteractions(applicationEventPublisher);
    }

    @Test
    void shouldRejectBlankObjectKey() {

        assertThrows(
                IllegalArgumentException.class,
                () -> reportStatusService.markReportGenerated(
                        101L,
                        "claim-token",
                        " ",
                        2048L
                )
        );

        verifyNoInteractions(
                executionReportRepository,
                applicationEventPublisher
        );
    }

    @Test
    void shouldRejectInvalidFileSize() {

        assertThrows(
                IllegalArgumentException.class,
                () -> reportStatusService.markReportGenerated(
                        101L,
                        "claim-token",
                        "reports/test.pdf",
                        0L
                )
        );

        verifyNoInteractions(
                executionReportRepository,
                applicationEventPublisher
        );
    }

}
