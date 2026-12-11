package com.ramya.shop.reportingservice.heartbeat;

import com.ramya.shop.reportingservice.config.ReportWorkerProperties;
import com.ramya.shop.reportingservice.service.ReportStatusService;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@Service
@Slf4j
public class ReportHeartbeatService {

    private final ReportStatusService reportStatusService;

    private final ReportWorkerProperties workerProperties;

    private final ScheduledExecutorService reportHeartbeatExecutor;


    public ReportHeartbeatService(
            ReportStatusService reportStatusService,
            ReportWorkerProperties workerProperties,
            @Qualifier("reportHeartbeatExecutor")
            ScheduledExecutorService reportHeartbeatExecutor
    ) {
        this.reportStatusService = reportStatusService;
        this.workerProperties = workerProperties;
        this.reportHeartbeatExecutor = reportHeartbeatExecutor;
    }


    public HeartbeatHandle startHeartbeat(
            Long reportId,
            String claimToken
    ) {

        if (reportId == null || reportId <= 0) {
            throw new IllegalArgumentException(
                    "Report ID must be greater than zero"
            );
        }

        if (claimToken == null || claimToken.isBlank()) {
            throw new IllegalArgumentException(
                    "Claim token must not be blank"
            );
        }

        HeartbeatHandle heartbeatHandle =
                new HeartbeatHandle();

        long heartbeatIntervalMs =
                workerProperties.getHeartbeatIntervalMs();

        ScheduledFuture<?> scheduledFuture =
                reportHeartbeatExecutor.scheduleWithFixedDelay(
                        () -> renewReportLease(
                                reportId,
                                claimToken,
                                heartbeatHandle
                        ),
                        heartbeatIntervalMs,
                        heartbeatIntervalMs,
                        TimeUnit.MILLISECONDS
                );

        heartbeatHandle.attachFuture(scheduledFuture);

        log.debug(
                "Report heartbeat started. Report ID: {}",
                reportId
        );

        return heartbeatHandle;
    }


    private void renewReportLease(
            Long reportId,
            String claimToken,
            HeartbeatHandle heartbeatHandle
    ) {

        if (heartbeatHandle.isStopped()) {
            return;
        }

        try {

            boolean renewed =
                    reportStatusService.renewLease(
                            reportId,
                            claimToken
                    );

            if (renewed) {

                log.debug(
                        "Report lease renewed successfully. Report ID: {}",
                        reportId
                );

                return;
            }

            boolean stillOwned =
                    reportStatusService.getOwnedReport(
                            reportId,
                            claimToken
                    ).isPresent();

            if (!stillOwned) {

                log.warn(
                        "Report ownership lost. Stopping heartbeat. "
                                + "Report ID: {}",
                        reportId
                );

                heartbeatHandle.close();

                return;
            }

            log.debug(
                    "Lease was not extended, but ownership remains valid. "
                            + "Report ID: {}",
                    reportId
            );

        } catch (Exception exception) {

            log.error(
                    "Report heartbeat renewal failed. Report ID: {}",
                    reportId,
                    exception
            );
        }
    }


    public static final class HeartbeatHandle implements AutoCloseable {

        private final AtomicBoolean stopped =
                new AtomicBoolean(false);

        private final AtomicReference<ScheduledFuture<?>> futureReference =
                new AtomicReference<>();


        private void attachFuture(
                ScheduledFuture<?> scheduledFuture
        ) {

            futureReference.set(scheduledFuture);

            if (stopped.get()) {
                scheduledFuture.cancel(false);
            }
        }


        public boolean isStopped() {

            return stopped.get();
        }


        @Override
        public void close() {

            if (!stopped.compareAndSet(false, true)) {
                return;
            }

            ScheduledFuture<?> scheduledFuture =
                    futureReference.get();

            if (scheduledFuture != null) {
                scheduledFuture.cancel(false);
            }
        }
    }
}
