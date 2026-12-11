package com.ramya.shop.reportingservice.heartbeat;

import com.ramya.shop.reportingservice.config.ReportWorkerProperties;
import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.service.ReportStatusService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportHeartbeatServiceTest {

    @Mock
    private ReportStatusService reportStatusService;

    @Mock
    private ReportWorkerProperties workerProperties;

    @Mock
    private ScheduledExecutorService reportHeartbeatExecutor;

    @Mock
    private ScheduledFuture<?> scheduledFuture;

    private ReportHeartbeatService reportHeartbeatService;

    private static final Long REPORT_ID = 101L;

    private static final long HEARTBEAT_INTERVAL = 60000L;

    private String claimToken;


    @BeforeEach
    void setUp() {

        claimToken = UUID.randomUUID().toString();

        reportHeartbeatService = new ReportHeartbeatService(
                reportStatusService,
                workerProperties,
                reportHeartbeatExecutor
        );
    }


    private void mockHeartbeatScheduling() {

        when(workerProperties.getHeartbeatIntervalMs())
                .thenReturn(HEARTBEAT_INTERVAL);

        doReturn(scheduledFuture)
                .when(reportHeartbeatExecutor)
                .scheduleWithFixedDelay(
                        any(Runnable.class),
                        eq(HEARTBEAT_INTERVAL),
                        eq(HEARTBEAT_INTERVAL),
                        eq(TimeUnit.MILLISECONDS)
                );
    }


    private Runnable captureHeartbeatTask() {

        ArgumentCaptor<Runnable> captor =
                ArgumentCaptor.forClass(Runnable.class);

        verify(reportHeartbeatExecutor)
                .scheduleWithFixedDelay(
                        captor.capture(),
                        eq(HEARTBEAT_INTERVAL),
                        eq(HEARTBEAT_INTERVAL),
                        eq(TimeUnit.MILLISECONDS)
                );

        return captor.getValue();
    }


    @Test
    void shouldScheduleHeartbeatSuccessfully() {

        mockHeartbeatScheduling();

        try (var handle = reportHeartbeatService.startHeartbeat(
                REPORT_ID, claimToken
        )) {

            assertNotNull(handle);
            assertFalse(handle.isStopped());

            captureHeartbeatTask();

            verifyNoInteractions(reportStatusService);
        }

        verify(scheduledFuture).cancel(false);
    }


    @Test
    void shouldContinueHeartbeatAfterSuccessfulRenewal() {

        mockHeartbeatScheduling();

        when(reportStatusService.renewLease(
                REPORT_ID, claimToken
        )).thenReturn(true);

        try (var handle = reportHeartbeatService.startHeartbeat(
                REPORT_ID, claimToken
        )) {

            Runnable task = captureHeartbeatTask();

            task.run();
            task.run();

            assertFalse(handle.isStopped());

            verify(reportStatusService, times(2))
                    .renewLease(REPORT_ID, claimToken);

            verify(reportStatusService, never())
                    .getOwnedReport(anyLong(), anyString());

            verify(scheduledFuture, never()).cancel(anyBoolean());
        }
    }


    @Test
    void shouldContinueHeartbeatWhenOwnershipRemainsValid() {

        mockHeartbeatScheduling();

        when(reportStatusService.renewLease(
                REPORT_ID, claimToken
        )).thenReturn(false);

        when(reportStatusService.getOwnedReport(
                REPORT_ID, claimToken
        )).thenReturn(Optional.of(new ExecutionReport()));

        try (var handle = reportHeartbeatService.startHeartbeat(
                REPORT_ID, claimToken
        )) {

            captureHeartbeatTask().run();

            assertFalse(handle.isStopped());

            verify(reportStatusService)
                    .getOwnedReport(REPORT_ID, claimToken);

            verify(scheduledFuture, never()).cancel(anyBoolean());
        }
    }


    @Test
    void shouldStopHeartbeatWhenOwnershipLost() {

        mockHeartbeatScheduling();

        when(reportStatusService.renewLease(
                REPORT_ID, claimToken
        )).thenReturn(false);

        when(reportStatusService.getOwnedReport(
                REPORT_ID, claimToken
        )).thenReturn(Optional.empty());

        try (var handle = reportHeartbeatService.startHeartbeat(
                REPORT_ID, claimToken
        )) {

            captureHeartbeatTask().run();

            assertTrue(handle.isStopped());

            verify(scheduledFuture).cancel(false);
        }

        verify(scheduledFuture, times(1)).cancel(false);
    }


    @Test
    void shouldContinueHeartbeatAfterTemporaryDatabaseFailure() {

        mockHeartbeatScheduling();

        when(reportStatusService.renewLease(
                REPORT_ID, claimToken
        )).thenThrow(
                new RuntimeException("Database unavailable")
        ).thenReturn(true);

        try (var handle = reportHeartbeatService.startHeartbeat(
                REPORT_ID, claimToken
        )) {

            Runnable task = captureHeartbeatTask();

            assertDoesNotThrow(task::run);

            assertFalse(handle.isStopped());

            assertDoesNotThrow(task::run);

            assertFalse(handle.isStopped());

            verify(reportStatusService, times(2))
                    .renewLease(REPORT_ID, claimToken);
        }
    }


    @Test
    void shouldContinueHeartbeatWhenOwnershipCheckThrowsException() {

        mockHeartbeatScheduling();

        when(reportStatusService.renewLease(
                REPORT_ID, claimToken
        )).thenReturn(false);

        when(reportStatusService.getOwnedReport(
                REPORT_ID, claimToken
        )).thenThrow(
                new RuntimeException("Database unavailable")
        ).thenReturn(Optional.of(new ExecutionReport()));

        try (var handle = reportHeartbeatService.startHeartbeat(
                REPORT_ID, claimToken
        )) {

            Runnable task = captureHeartbeatTask();

            assertDoesNotThrow(task::run);
            assertFalse(handle.isStopped());

            assertDoesNotThrow(task::run);
            assertFalse(handle.isStopped());

            verify(reportStatusService, times(2))
                    .getOwnedReport(REPORT_ID, claimToken);
        }
    }


    @Test
    void shouldCancelHeartbeatWhenHandleClosed() {

        mockHeartbeatScheduling();

        var handle = reportHeartbeatService.startHeartbeat(
                REPORT_ID, claimToken
        );

        handle.close();

        assertTrue(handle.isStopped());

        verify(scheduledFuture).cancel(false);
    }


    @Test
    void shouldCancelHeartbeatOnlyOnce() {

        mockHeartbeatScheduling();

        var handle = reportHeartbeatService.startHeartbeat(
                REPORT_ID, claimToken
        );

        handle.close();
        handle.close();
        handle.close();

        assertTrue(handle.isStopped());

        verify(scheduledFuture, times(1)).cancel(false);
    }


    @Test
    void shouldNotRenewLeaseAfterHeartbeatStopped() {

        mockHeartbeatScheduling();

        var handle = reportHeartbeatService.startHeartbeat(
                REPORT_ID, claimToken
        );

        Runnable task = captureHeartbeatTask();

        handle.close();

        task.run();

        verifyNoInteractions(reportStatusService);

        assertTrue(handle.isStopped());
    }


    @Test
    void shouldCloseHeartbeatAutomaticallyOnException() {

        mockHeartbeatScheduling();

        assertThrows(IllegalStateException.class, () -> {

            try (var handle =
                         reportHeartbeatService.startHeartbeat(
                                 REPORT_ID, claimToken
                         )) {

                throw new IllegalStateException(
                        "Report generation failed"
                );
            }
        });

        verify(scheduledFuture).cancel(false);
    }


    @Test
    void shouldSupportConcurrentHeartbeatCancellation()
            throws Exception {

        mockHeartbeatScheduling();

        var handle = reportHeartbeatService.startHeartbeat(
                REPORT_ID, claimToken
        );

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch readyLatch = new CountDownLatch(2);

        CountDownLatch startLatch = new CountDownLatch(1);

        Callable<Void> closeTask = () -> {

            readyLatch.countDown();

            if (!startLatch.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Start latch timed out"
                );
            }

            handle.close();

            return null;
        };

        try {

            Future<Void> first = executor.submit(closeTask);

            Future<Void> second = executor.submit(closeTask);

            assertTrue(
                    readyLatch.await(5, TimeUnit.SECONDS)
            );

            startLatch.countDown();

            first.get(5, TimeUnit.SECONDS);
            second.get(5, TimeUnit.SECONDS);

            assertTrue(handle.isStopped());

            verify(scheduledFuture, times(1)).cancel(false);

        } finally {

            startLatch.countDown();

            executor.shutdownNow();

            executor.awaitTermination(5, TimeUnit.SECONDS);

            handle.close();
        }
    }


    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L, -100L})
    void shouldRejectInvalidReportId(Long reportId) {

        assertThrows(
                IllegalArgumentException.class,
                () -> reportHeartbeatService.startHeartbeat(
                        reportId, claimToken
                )
        );

        verifyNoInteractions(
                reportHeartbeatExecutor,
                reportStatusService
        );
    }


    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void shouldRejectInvalidClaimToken(String invalidToken) {

        assertThrows(
                IllegalArgumentException.class,
                () -> reportHeartbeatService.startHeartbeat(
                        REPORT_ID, invalidToken
                )
        );

        verifyNoInteractions(
                reportHeartbeatExecutor,
                reportStatusService
        );
    }


    @Test
    void shouldPropagateExecutorRejection() {

        when(workerProperties.getHeartbeatIntervalMs())
                .thenReturn(HEARTBEAT_INTERVAL);

        when(reportHeartbeatExecutor.scheduleWithFixedDelay(
                any(Runnable.class),
                eq(HEARTBEAT_INTERVAL),
                eq(HEARTBEAT_INTERVAL),
                eq(TimeUnit.MILLISECONDS)
        )).thenThrow(
                new RejectedExecutionException(
                        "Heartbeat executor unavailable"
                )
        );

        assertThrows(
                RejectedExecutionException.class,
                () -> reportHeartbeatService.startHeartbeat(
                        REPORT_ID, claimToken
                )
        );

        verifyNoInteractions(reportStatusService);
    }
}
