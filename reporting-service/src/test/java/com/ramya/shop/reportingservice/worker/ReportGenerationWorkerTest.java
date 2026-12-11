package com.ramya.shop.reportingservice.worker;

import com.ramya.shop.reportingservice.config.ReportWorkerProperties;
import com.ramya.shop.reportingservice.repository.ExecutionReportRepository;
import com.ramya.shop.reportingservice.service.ReportGenerationProcessor;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ramya.shop.reportingservice.enums.ReportStatus;

import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@ExtendWith(MockitoExtension.class)
class ReportGenerationWorkerTest {

    @Mock
    private ExecutionReportRepository executionReportRepository;

    @Mock
    private ReportGenerationProcessor reportGenerationProcessor;

    @Mock
    private ThreadPoolTaskExecutor reportGenerationExecutor;

    private ReportWorkerProperties workerProperties;

    private ReportGenerationWorker reportGenerationWorker;

    private static final Long REPORT_ID = 101L;

    @BeforeEach
    void setUp() {

        workerProperties = new ReportWorkerProperties();

        workerProperties.setEnabled(true);

        reportGenerationWorker =
                new ReportGenerationWorker(
                        executionReportRepository,
                        reportGenerationProcessor,
                        workerProperties,
                        reportGenerationExecutor
                );
    }

    @Test
    void shouldRejectSubmissionWhenWorkerIsDisabled() {

        workerProperties.setEnabled(false);

        boolean submitted =
                reportGenerationWorker.trySubmitReport(REPORT_ID);

        assertFalse(submitted);

        verifyNoInteractions(reportGenerationExecutor);

        verifyNoInteractions(reportGenerationProcessor);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L, -100L})
    void shouldRejectInvalidReportId(Long reportId) {

        boolean submitted =
                reportGenerationWorker.trySubmitReport(reportId);

        assertFalse(submitted);

        verifyNoInteractions(reportGenerationExecutor);

        verifyNoInteractions(reportGenerationProcessor);
    }

    @Test
    void shouldSubmitValidReportSuccessfully() {

        boolean submitted =
                reportGenerationWorker.trySubmitReport(REPORT_ID);

        assertTrue(submitted);

        ArgumentCaptor<Runnable> taskCaptor =
                ArgumentCaptor.forClass(Runnable.class);

        verify(reportGenerationExecutor)
                .execute(taskCaptor.capture());

        verifyNoInteractions(reportGenerationProcessor);

        Runnable submittedTask = taskCaptor.getValue();

        submittedTask.run();

        verify(reportGenerationProcessor, times(1))
                .processReport(REPORT_ID);
    }

    @Test
    void shouldPreventDuplicateReportSubmission() {

        boolean firstSubmission =
                reportGenerationWorker.trySubmitReport(REPORT_ID);

        boolean secondSubmission =
                reportGenerationWorker.trySubmitReport(REPORT_ID);

        assertTrue(firstSubmission);

        assertFalse(secondSubmission);

        verify(reportGenerationExecutor, times(1))
                .execute(any(Runnable.class));
    }

    @Test
    void shouldAllowSubmissionAfterTaskCompletion() {

        assertTrue(
                reportGenerationWorker.trySubmitReport(REPORT_ID)
        );

        ArgumentCaptor<Runnable> taskCaptor =
                ArgumentCaptor.forClass(Runnable.class);

        verify(reportGenerationExecutor)
                .execute(taskCaptor.capture());

        taskCaptor.getValue().run();

        assertTrue(
                reportGenerationWorker.trySubmitReport(REPORT_ID)
        );

        verify(reportGenerationExecutor, times(2))
                .execute(any(Runnable.class));
    }

    @Test
    void shouldRemoveReportFromTrackingWhenProcessingFails() {

        doThrow(
                new IllegalStateException(
                        "Unexpected processing failure"
                )
        ).when(reportGenerationProcessor)
                .processReport(REPORT_ID);

        assertTrue(
                reportGenerationWorker.trySubmitReport(REPORT_ID)
        );

        ArgumentCaptor<Runnable> taskCaptor =
                ArgumentCaptor.forClass(Runnable.class);

        verify(reportGenerationExecutor)
                .execute(taskCaptor.capture());

        assertDoesNotThrow(() ->
                taskCaptor.getValue().run()
        );

        assertTrue(
                reportGenerationWorker.trySubmitReport(REPORT_ID)
        );

        verify(reportGenerationExecutor, times(2))
                .execute(any(Runnable.class));
    }

    @Test
    void shouldAllowRetryAfterExecutorRejection() {

        doThrow(
                new TaskRejectedException(
                        "Executor capacity exhausted"
                )
        ).doNothing()
                .when(reportGenerationExecutor)
                .execute(any(Runnable.class));

        boolean firstSubmission =
                reportGenerationWorker.trySubmitReport(REPORT_ID);

        boolean secondSubmission =
                reportGenerationWorker.trySubmitReport(REPORT_ID);

        assertFalse(firstSubmission);

        assertTrue(secondSubmission);

        verify(reportGenerationExecutor, times(2))
                .execute(any(Runnable.class));

        verifyNoInteractions(reportGenerationProcessor);
    }

    @Test
    void shouldAllowRetryAfterUnexpectedExecutorException() {

        doThrow(
                new IllegalStateException(
                        "Executor unavailable"
                )
        ).doNothing()
                .when(reportGenerationExecutor)
                .execute(any(Runnable.class));

        assertFalse(
                reportGenerationWorker.trySubmitReport(REPORT_ID)
        );

        assertTrue(
                reportGenerationWorker.trySubmitReport(REPORT_ID)
        );

        verify(reportGenerationExecutor, times(2))
                .execute(any(Runnable.class));
    }

    private void mockExecutorCapacity(
            int maxPoolSize,
            int activeCount,
            int remainingQueueCapacity
    ) {

        ThreadPoolExecutor threadPoolExecutor =
                mock(ThreadPoolExecutor.class);

        BlockingQueue<Runnable> queue =
                new LinkedBlockingQueue<>(
                        Math.max(1, remainingQueueCapacity)
                );

        if (remainingQueueCapacity == 0) {
            queue.add(() -> {});
        }

        when(reportGenerationExecutor.getMaxPoolSize())
                .thenReturn(maxPoolSize);

        when(reportGenerationExecutor.getActiveCount())
                .thenReturn(activeCount);

        when(reportGenerationExecutor.getThreadPoolExecutor())
                .thenReturn(threadPoolExecutor);

        when(threadPoolExecutor.getQueue())
                .thenReturn(queue);
    }

    @Test
    void shouldNotPollWhenWorkerIsDisabled() {

        workerProperties.setEnabled(false);

        reportGenerationWorker.pollPendingReports();

        verifyNoInteractions(executionReportRepository);
        verifyNoInteractions(reportGenerationExecutor);
        verifyNoInteractions(reportGenerationProcessor);
    }

    @Test
    void shouldNotPollWhenExecutorCapacityIsExhausted() {

        mockExecutorCapacity(4, 4, 0);

        reportGenerationWorker.pollPendingReports();

        verifyNoInteractions(executionReportRepository);
        verifyNoInteractions(reportGenerationProcessor);

        verify(reportGenerationExecutor, never())
                .execute(any(Runnable.class));
    }

    @Test
    void shouldNotSubmitWhenNoEligibleReportsExist() {

        mockExecutorCapacity(4, 0, 10);

        when(executionReportRepository.findPendingReportIds(
                eq(ReportStatus.PENDING),
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(List.of());

        reportGenerationWorker.pollPendingReports();

        verify(executionReportRepository, times(1))
                .findPendingReportIds(
                        eq(ReportStatus.PENDING),
                        any(LocalDateTime.class),
                        any(Pageable.class)
                );

        verify(reportGenerationExecutor, never())
                .execute(any(Runnable.class));

        verifyNoInteractions(reportGenerationProcessor);
    }

    @Test
    void shouldSubmitEligiblePendingReports() {

        mockExecutorCapacity(4, 0, 10);

        when(executionReportRepository.findPendingReportIds(
                eq(ReportStatus.PENDING),
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(List.of(101L, 102L, 103L));

        reportGenerationWorker.pollPendingReports();

        ArgumentCaptor<Runnable> taskCaptor =
                ArgumentCaptor.forClass(Runnable.class);

        verify(reportGenerationExecutor, times(3))
                .execute(taskCaptor.capture());

        verifyNoInteractions(reportGenerationProcessor);

        for (Runnable task : taskCaptor.getAllValues()) {
            task.run();
        }

        verify(reportGenerationProcessor, times(1))
                .processReport(101L);

        verify(reportGenerationProcessor, times(1))
                .processReport(102L);

        verify(reportGenerationProcessor, times(1))
                .processReport(103L);

        verifyNoMoreInteractions(reportGenerationProcessor);
    }

    @Test
    void shouldRespectConfiguredBatchSize() {

        workerProperties.setBatchSize(2);

        mockExecutorCapacity(4, 0, 10);

        when(executionReportRepository.findPendingReportIds(
                eq(ReportStatus.PENDING),
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(List.of(101L, 102L));

        reportGenerationWorker.pollPendingReports();

        ArgumentCaptor<Pageable> pageableCaptor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(executionReportRepository)
                .findPendingReportIds(
                        eq(ReportStatus.PENDING),
                        any(LocalDateTime.class),
                        pageableCaptor.capture()
                );

        assertEquals(
                2,
                pageableCaptor.getValue().getPageSize()
        );

        verify(reportGenerationExecutor, times(2))
                .execute(any(Runnable.class));
    }

    @Test
    void shouldLimitSubmissionBasedOnExecutorCapacity() {

        workerProperties.setBatchSize(5);

        mockExecutorCapacity(4, 3, 1);

        when(executionReportRepository.findPendingReportIds(
                eq(ReportStatus.PENDING),
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(List.of(101L, 102L));

        reportGenerationWorker.pollPendingReports();

        ArgumentCaptor<Pageable> pageableCaptor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(executionReportRepository)
                .findPendingReportIds(
                        eq(ReportStatus.PENDING),
                        any(LocalDateTime.class),
                        pageableCaptor.capture()
                );

        assertEquals(
                2,
                pageableCaptor.getValue().getPageSize()
        );

        verify(reportGenerationExecutor, times(2))
                .execute(any(Runnable.class));
    }

    @Test
    void shouldSkipAlreadySubmittedReportsDuringPolling() {

        workerProperties.setBatchSize(2);

        mockExecutorCapacity(4, 0, 10);

        // Report 101 was submitted through immediate trigger
        assertTrue(
                reportGenerationWorker.trySubmitReport(101L)
        );

        when(executionReportRepository.findPendingReportIds(
                eq(ReportStatus.PENDING),
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(List.of(101L, 102L, 103L));

        reportGenerationWorker.pollPendingReports();

        ArgumentCaptor<Pageable> pageableCaptor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(executionReportRepository)
                .findPendingReportIds(
                        eq(ReportStatus.PENDING),
                        any(LocalDateTime.class),
                        pageableCaptor.capture()
                );

        assertEquals(
                3,
                pageableCaptor.getValue().getPageSize()
        );

        ArgumentCaptor<Runnable> taskCaptor =
                ArgumentCaptor.forClass(Runnable.class);

        verify(reportGenerationExecutor, times(3))
                .execute(taskCaptor.capture());

        for (Runnable task : taskCaptor.getAllValues()) {
            task.run();
        }

        verify(reportGenerationProcessor, times(1))
                .processReport(101L);

        verify(reportGenerationProcessor, times(1))
                .processReport(102L);

        verify(reportGenerationProcessor, times(1))
                .processReport(103L);

        verifyNoMoreInteractions(reportGenerationProcessor);
    }

    @Test
    void shouldRecoverRejectedImmediateSubmissionThroughScheduler() {

        mockExecutorCapacity(4, 0, 10);

        doThrow(
                new TaskRejectedException(
                        "Executor capacity exhausted"
                )
        ).doNothing()
                .when(reportGenerationExecutor)
                .execute(any(Runnable.class));

        // Immediate submission fails
        boolean immediateSubmission =
                reportGenerationWorker.trySubmitReport(101L);

        assertFalse(immediateSubmission);

        // Scheduler later discovers the pending report
        when(executionReportRepository.findPendingReportIds(
                eq(ReportStatus.PENDING),
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(List.of(101L));

        reportGenerationWorker.pollPendingReports();

        ArgumentCaptor<Runnable> taskCaptor =
                ArgumentCaptor.forClass(Runnable.class);

        verify(reportGenerationExecutor, times(2))
                .execute(taskCaptor.capture());

        // Only the second submission was accepted
        Runnable acceptedTask =
                taskCaptor.getAllValues().get(1);

        acceptedTask.run();

        verify(reportGenerationProcessor, times(1))
                .processReport(101L);
    }

    @Test
    void shouldPreventConcurrentDuplicateSubmissions()
            throws Exception {

        ExecutorService executorService =
                Executors.newFixedThreadPool(2);

        CountDownLatch readyLatch =
                new CountDownLatch(2);

        CountDownLatch startLatch =
                new CountDownLatch(1);

        try {

            Callable<Boolean> submissionTask = () -> {

                readyLatch.countDown();

                if (!startLatch.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException(
                            "Start signal not received"
                    );
                }

                return reportGenerationWorker
                        .trySubmitReport(101L);
            };

            Future<Boolean> firstFuture =
                    executorService.submit(submissionTask);

            Future<Boolean> secondFuture =
                    executorService.submit(submissionTask);

            assertTrue(
                    readyLatch.await(5, TimeUnit.SECONDS)
            );

            startLatch.countDown();

            boolean firstResult =
                    firstFuture.get(5, TimeUnit.SECONDS);

            boolean secondResult =
                    secondFuture.get(5, TimeUnit.SECONDS);

            assertTrue(firstResult ^ secondResult);

            verify(reportGenerationExecutor, times(1))
                    .execute(any(Runnable.class));

        } finally {

            startLatch.countDown();

            executorService.shutdownNow();
        }
    }





}