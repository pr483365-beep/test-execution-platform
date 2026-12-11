package com.ramya.shop.reportingservice.worker;

import com.ramya.shop.reportingservice.config.ReportWorkerProperties;
import com.ramya.shop.reportingservice.enums.ReportStatus;
import com.ramya.shop.reportingservice.repository.ExecutionReportRepository;
import com.ramya.shop.reportingservice.service.ReportGenerationProcessor;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Slf4j
public class ReportGenerationWorker {

    private final ExecutionReportRepository executionReportRepository;

    private final ReportGenerationProcessor reportGenerationProcessor;

    private final ReportWorkerProperties workerProperties;

    private final ThreadPoolTaskExecutor reportGenerationExecutor;

    private final Set<Long> inFlightReportIds =
            ConcurrentHashMap.newKeySet();

    public ReportGenerationWorker(
            ExecutionReportRepository executionReportRepository,
            ReportGenerationProcessor reportGenerationProcessor,
            ReportWorkerProperties workerProperties,
            @Qualifier("reportGenerationExecutor")
            ThreadPoolTaskExecutor reportGenerationExecutor
    ) {

        this.executionReportRepository =
                executionReportRepository;

        this.reportGenerationProcessor =
                reportGenerationProcessor;

        this.workerProperties =
                workerProperties;

        this.reportGenerationExecutor =
                reportGenerationExecutor;
    }

    @Scheduled(
            fixedDelayString =
                    "${report.worker.polling-interval-ms:15000}"
    )
    public void pollPendingReports() {

        if (!workerProperties.isEnabled()) {
            return;
        }

        int availableCapacity =
                calculateAvailableCapacity();

        if (availableCapacity <= 0) {

            log.debug(
                    "Report executor has no available capacity"
            );

            return;
        }

        int submissionLimit = Math.min(
                workerProperties.getBatchSize(),
                availableCapacity
        );

        int fetchLimit =
                submissionLimit + inFlightReportIds.size();

        LocalDateTime currentTime =
                LocalDateTime.now(ZoneOffset.UTC);

        List<Long> pendingReportIds =
                executionReportRepository.findPendingReportIds(
                        ReportStatus.PENDING,
                        currentTime,
                        PageRequest.of(0, fetchLimit)
                );

        int submittedCount = 0;

        for (Long reportId : pendingReportIds) {

            if (submittedCount >= submissionLimit) {
                break;
            }

            if (calculateAvailableCapacity() <= 0) {
                break;
            }

            if (trySubmitReport(reportId)) {

                submittedCount++;
            }
        }

        if (submittedCount > 0) {

            log.info(
                    "Submitted {} pending reports for generation",
                    submittedCount
            );
        }
    }

    private int calculateAvailableCapacity() {

        int maximumPoolSize =
                reportGenerationExecutor.getMaxPoolSize();

        int activeThreadCount =
                reportGenerationExecutor.getActiveCount();

        int remainingQueueCapacity =
                reportGenerationExecutor
                        .getThreadPoolExecutor()
                        .getQueue()
                        .remainingCapacity();

        int availableThreadCapacity = Math.max(
                0,
                maximumPoolSize - activeThreadCount
        );

        return availableThreadCapacity
                + remainingQueueCapacity;
    }

    private boolean submitReport(Long reportId) {

        try {

            reportGenerationExecutor.execute(() -> {

                try {

                    reportGenerationProcessor.processReport(
                            reportId
                    );

                } catch (Exception exception) {

                    log.error(
                            "Unexpected report processing error. "
                                    + "Report ID: {}",
                            reportId,
                            exception
                    );

                } finally {

                    inFlightReportIds.remove(reportId);
                }
            });

            return true;

        } catch (TaskRejectedException exception) {

            inFlightReportIds.remove(reportId);

            log.warn(
                    "Report submission rejected. "
                            + "Report ID: {}",
                    reportId
            );

            return false;

        } catch (RuntimeException exception) {

            inFlightReportIds.remove(reportId);

            log.error(
                    "Unable to submit report for processing. "
                            + "Report ID: {}",
                    reportId,
                    exception
            );

            return false;
        }
    }

    public boolean trySubmitReport(Long reportId) {

        if (!workerProperties.isEnabled()) {
            return false;
        }

        if (reportId == null || reportId <= 0) {

            log.warn(
                    "Invalid report ID for submission: {}",
                    reportId
            );

            return false;
        }

        if (!inFlightReportIds.add(reportId)) {

            log.debug(
                    "Report is already submitted for processing. "
                            + "Report ID: {}",
                    reportId
            );

            return false;
        }

        return submitReport(reportId);
    }
}