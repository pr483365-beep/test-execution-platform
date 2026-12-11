package com.ramya.shop.reportingservice.worker;

import com.ramya.shop.reportingservice.config.ReportWorkerProperties;
import com.ramya.shop.reportingservice.enums.ReportRecoveryResult;
import com.ramya.shop.reportingservice.enums.ReportStatus;
import com.ramya.shop.reportingservice.repository.ExecutionReportRepository;
import com.ramya.shop.reportingservice.service.ReportStatusService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportRecoverySchedulerTest {

    @Mock
    private ExecutionReportRepository executionReportRepository;

    @Mock
    private ReportStatusService reportStatusService;

    @Mock
    private ReportWorkerProperties workerProperties;

    @InjectMocks
    private ReportRecoveryScheduler reportRecoveryScheduler;


    private void enableRecovery(int batchSize) {

        when(workerProperties.isEnabled())
                .thenReturn(true);

        when(workerProperties.getRecoveryBatchSize())
                .thenReturn(batchSize);
    }


    private void mockExpiredReports(List<Long> reportIds) {

        when(executionReportRepository.findExpiredReportIds(
                eq(ReportStatus.GENERATING),
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(reportIds);
    }


    @Test
    void shouldSkipRecoveryWhenWorkerDisabled() {

        when(workerProperties.isEnabled())
                .thenReturn(false);

        reportRecoveryScheduler.recoverExpiredReports();

        verifyNoInteractions(
                executionReportRepository,
                reportStatusService
        );
    }


    @Test
    void shouldSkipRecoveryWhenNoExpiredReportsExist() {

        enableRecovery(50);

        mockExpiredReports(List.of());

        reportRecoveryScheduler.recoverExpiredReports();

        verifyNoInteractions(reportStatusService);
    }


    @Test
    void shouldUseConfiguredRecoveryBatchSize() {

        enableRecovery(25);

        mockExpiredReports(List.of());

        reportRecoveryScheduler.recoverExpiredReports();

        ArgumentCaptor<Pageable> captor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(executionReportRepository)
                .findExpiredReportIds(
                        eq(ReportStatus.GENERATING),
                        any(LocalDateTime.class),
                        captor.capture()
                );

        Pageable pageable = captor.getValue();

        assertEquals(0, pageable.getPageNumber());

        assertEquals(25, pageable.getPageSize());
    }


    @Test
    void shouldUseCurrentUtcTimeForExpiredLeaseDiscovery() {

        enableRecovery(50);

        mockExpiredReports(List.of());

        LocalDateTime before =
                LocalDateTime.now(ZoneOffset.UTC);

        reportRecoveryScheduler.recoverExpiredReports();

        LocalDateTime after =
                LocalDateTime.now(ZoneOffset.UTC);

        ArgumentCaptor<LocalDateTime> captor =
                ArgumentCaptor.forClass(LocalDateTime.class);

        verify(executionReportRepository)
                .findExpiredReportIds(
                        eq(ReportStatus.GENERATING),
                        captor.capture(),
                        any(Pageable.class)
                );

        LocalDateTime capturedTime = captor.getValue();

        assertFalse(capturedTime.isBefore(before));

        assertFalse(capturedTime.isAfter(after));
    }


    @Test
    void shouldRecoverSingleExpiredReport() {

        enableRecovery(50);

        mockExpiredReports(List.of(101L));

        when(reportStatusService.recoverExpiredReport(101L))
                .thenReturn(ReportRecoveryResult.REQUEUED);

        reportRecoveryScheduler.recoverExpiredReports();

        verify(reportStatusService)
                .recoverExpiredReport(101L);
    }


    @Test
    void shouldProcessAllRecoveryResults() {

        enableRecovery(50);

        mockExpiredReports(List.of(101L, 102L, 103L));

        when(reportStatusService.recoverExpiredReport(101L))
                .thenReturn(ReportRecoveryResult.REQUEUED);

        when(reportStatusService.recoverExpiredReport(102L))
                .thenReturn(ReportRecoveryResult.FAILED);

        when(reportStatusService.recoverExpiredReport(103L))
                .thenReturn(ReportRecoveryResult.SKIPPED);

        assertDoesNotThrow(() ->
                reportRecoveryScheduler.recoverExpiredReports()
        );

        verify(reportStatusService)
                .recoverExpiredReport(101L);

        verify(reportStatusService)
                .recoverExpiredReport(102L);

        verify(reportStatusService)
                .recoverExpiredReport(103L);

        verifyNoMoreInteractions(reportStatusService);
    }


    @Test
    void shouldHandleExpiredReportDiscoveryFailure() {

        enableRecovery(50);

        when(executionReportRepository.findExpiredReportIds(
                eq(ReportStatus.GENERATING),
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenThrow(
                new RuntimeException("Database unavailable")
        );

        assertDoesNotThrow(() ->
                reportRecoveryScheduler.recoverExpiredReports()
        );

        verifyNoInteractions(reportStatusService);
    }


    @Test
    void shouldContinueRecoveryWhenOneReportFails() {

        enableRecovery(50);

        mockExpiredReports(
                List.of(101L, 102L, 103L)
        );

        when(reportStatusService.recoverExpiredReport(101L))
                .thenReturn(ReportRecoveryResult.REQUEUED);

        when(reportStatusService.recoverExpiredReport(102L))
                .thenThrow(
                        new RuntimeException("Recovery failed")
                );

        when(reportStatusService.recoverExpiredReport(103L))
                .thenReturn(ReportRecoveryResult.FAILED);

        assertDoesNotThrow(() ->
                reportRecoveryScheduler.recoverExpiredReports()
        );

        verify(reportStatusService)
                .recoverExpiredReport(101L);

        verify(reportStatusService)
                .recoverExpiredReport(102L);

        verify(reportStatusService)
                .recoverExpiredReport(103L);
    }


    @Test
    void shouldAllowRecoveryOnSubsequentSchedulerExecution() {

        enableRecovery(50);

        mockExpiredReports(List.of(101L));

        when(reportStatusService.recoverExpiredReport(101L))
                .thenThrow(
                        new RuntimeException("Temporary failure")
                )
                .thenReturn(ReportRecoveryResult.REQUEUED);

        assertDoesNotThrow(() ->
                reportRecoveryScheduler.recoverExpiredReports()
        );

        assertDoesNotThrow(() ->
                reportRecoveryScheduler.recoverExpiredReports()
        );

        verify(reportStatusService, times(2))
                .recoverExpiredReport(101L);
    }
}