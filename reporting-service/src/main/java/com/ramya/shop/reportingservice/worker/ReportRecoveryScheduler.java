package com.ramya.shop.reportingservice.worker;

import com.ramya.shop.reportingservice.config.ReportWorkerProperties;
import com.ramya.shop.reportingservice.enums.ReportRecoveryResult;
import com.ramya.shop.reportingservice.enums.ReportStatus;
import com.ramya.shop.reportingservice.repository.ExecutionReportRepository;
import com.ramya.shop.reportingservice.service.ReportStatusService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class ReportRecoveryScheduler {

    private final ExecutionReportRepository executionReportRepository;

    private final ReportStatusService reportStatusService;

    private final ReportWorkerProperties workerProperties;


    @Scheduled(
            fixedDelayString =
                    "${report.worker.recovery-interval-ms:30000}"
    )
    public void recoverExpiredReports() {

        if (!workerProperties.isEnabled()) {
            return;
        }

        LocalDateTime currentTime =
                LocalDateTime.now(ZoneOffset.UTC);

        int recoveryBatchSize =
                workerProperties.getRecoveryBatchSize();

        List<Long> expiredReportIds;

        try {

            expiredReportIds =
                    executionReportRepository.findExpiredReportIds(
                            ReportStatus.GENERATING,
                            currentTime,
                            PageRequest.of(0, recoveryBatchSize)
                    );

        } catch (Exception exception) {

            log.error(
                    "Unable to discover expired report leases",
                    exception
            );

            return;
        }

        if (expiredReportIds.isEmpty()) {
            return;
        }

        int requeuedCount = 0;
        int failedCount = 0;
        int skippedCount = 0;
        int errorCount = 0;

        for (Long reportId : expiredReportIds) {

            try {

                ReportRecoveryResult recoveryResult =
                        reportStatusService.recoverExpiredReport(
                                reportId
                        );

                switch (recoveryResult) {

                    case REQUEUED -> requeuedCount++;

                    case FAILED -> failedCount++;

                    case SKIPPED -> skippedCount++;
                }

            } catch (Exception exception) {

                errorCount++;

                log.error(
                        "Unable to recover expired report. Report ID: {}",
                        reportId,
                        exception
                );
            }
        }

        log.info(
                "Report recovery completed. "
                        + "Discovered: {}, Requeued: {}, "
                        + "Failed: {}, Skipped: {}, Errors: {}",
                expiredReportIds.size(),
                requeuedCount,
                failedCount,
                skippedCount,
                errorCount
        );
    }
}
