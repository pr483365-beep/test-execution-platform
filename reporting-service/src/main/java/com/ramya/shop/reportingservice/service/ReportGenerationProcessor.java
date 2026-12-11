package com.ramya.shop.reportingservice.service;

import com.ramya.shop.reportingservice.dto.execution.*;
import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.enums.ReportType;
import com.ramya.shop.reportingservice.heartbeat.ReportHeartbeatService;
import com.ramya.shop.reportingservice.service.pdf.PdfGenerationService;
import com.ramya.shop.reportingservice.service.storage.S3ObjectKeyGenerator;
import com.ramya.shop.reportingservice.service.storage.S3StorageService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.ramya.shop.reportingservice.retry.ReportFailureClassifier;
import com.ramya.shop.reportingservice.enums.ReportFailureType;
import com.ramya.shop.reportingservice.enums.ReportRetryResult;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportGenerationProcessor {

    private final ReportStatusService reportStatusService;

    private final ExecutionDataService executionDataService;

    private final PdfGenerationService pdfGenerationService;

    private final S3ObjectKeyGenerator s3ObjectKeyGenerator;

    private final S3StorageService s3StorageService;

    private final ReportFailureClassifier reportFailureClassifier;

    private final ReportHeartbeatService reportHeartbeatService;

    public void processReport(Long reportId) {

        Optional<String> claimTokenOptional =
                reportStatusService.claimReport(reportId);

        if (claimTokenOptional.isEmpty()) {

            log.debug(
                    "Unable to claim report. Report ID: {}",
                    reportId
            );

            return;
        }

        String claimToken = claimTokenOptional.get();

        try (
                ReportHeartbeatService.HeartbeatHandle heartbeat =
                        reportHeartbeatService.startHeartbeat(
                                reportId,
                                claimToken
                        )
        ) {

            try {

                Optional<ExecutionReport> reportOptional =
                        reportStatusService.getOwnedReport(
                                reportId,
                                claimToken
                        );

                if (reportOptional.isEmpty()) {

                    log.warn(
                            "Report ownership lost before generation. Report ID: {}",
                            reportId
                    );

                    return;
                }

                ExecutionReport report = reportOptional.get();

                generateAndStoreReport(report, claimToken);

            } catch (Exception exception) {

                log.error(
                        "Report generation failed. Report ID: {}",
                        reportId,
                        exception
                );

                handleReportFailure(
                        reportId,
                        claimToken,
                        exception
                );
            }

        } catch (Exception exception) {

            log.error(
                    "Report heartbeat lifecycle failed. Report ID: {}",
                    reportId,
                    exception
            );

            // If heartbeat startup fails, the claimed report
            // can be recovered after its lease expires.
        }
    }

    private void handleReportFailure(
            Long reportId,
            String claimToken,
            Exception exception
    ) {

        try {

            ReportFailureType failureType =
                    reportFailureClassifier.classify(exception);

            log.info(
                    "Report failure classified. Report ID: {}, Failure type: {}",
                    reportId,
                    failureType
            );

            switch (failureType) {

                case TRANSIENT -> handleTransientFailure(
                        reportId,
                        claimToken
                );

                case PERMANENT -> markReportAsFailed(
                        reportId,
                        claimToken,
                        "Report generation failed due to a non-retryable error"
                );

                case UNKNOWN -> markReportAsFailed(
                        reportId,
                        claimToken,
                        "Unable to generate execution report"
                );
            }

        } catch (Exception statusUpdateException) {

            log.error(
                    "Unable to handle report generation failure. "
                            + "Lease recovery may be required. Report ID: {}",
                    reportId,
                    statusUpdateException
            );
        }
    }

    private void handleTransientFailure(
            Long reportId,
            String claimToken
    ) {

        ReportRetryResult retryResult =
                reportStatusService.scheduleReportRetry(
                        reportId,
                        claimToken,
                        "Temporary report generation failure"
                );

        switch (retryResult) {

            case SCHEDULED -> log.info(
                    "Automatic report retry scheduled. Report ID: {}",
                    reportId
            );

            case EXHAUSTED -> {

                log.warn(
                        "Automatic report retries exhausted. Report ID: {}",
                        reportId
                );

                markReportAsFailed(
                        reportId,
                        claimToken,
                        "Report generation failed after exhausting automatic retries"
                );
            }

            case OWNERSHIP_LOST -> log.warn(
                    "Retry scheduling stopped due to lost ownership. Report ID: {}",
                    reportId
            );

            case REJECTED -> log.warn(
                    "Automatic retry scheduling rejected by database. Report ID: {}",
                    reportId
            );
        }
    }

    private void markReportAsFailed(
            Long reportId,
            String claimToken,
            String errorMessage
    ) {

        boolean markedAsFailed =
                reportStatusService.markReportFailed(
                        reportId,
                        claimToken,
                        errorMessage
                );

        if (!markedAsFailed) {

            log.warn(
                    "Report failure transition rejected. Report ID: {}",
                    reportId
            );
        }
    }

    private void generateAndStoreReport(
            ExecutionReport report,
            String claimToken
    ) {

        Long reportId = report.getId();

        Long executionId = report.getExecutionId();

        TestExecutionResponse execution;

        List<TestExecutionResultDetailsResponse> testCaseResults =
                List.of();

        if (report.getReportType() == ReportType.DETAILED) {

            TestExecutionDetailsResponse executionDetails =
                    executionDataService.getExecutionDetails(
                            executionId
                    );

            execution = executionDetails.getExecution();

            testCaseResults =
                    executionDetails.getTestCaseResults();

        } else {

            execution =
                    executionDataService.getExecutionMetadata(
                            executionId
                    );
        }

        executionDataService.validateReportEligibility(execution);

        executionDataService.validateExecutionRevision(
                report.getExecutionRevision(),
                execution
        );

        if (!verifyOwnership(reportId, claimToken)) {
            return;
        }

        byte[] pdfBytes = pdfGenerationService.generateReport(
                execution,
                report,
                testCaseResults
        );

        if (!verifyOwnership(reportId, claimToken)) {
            return;
        }

        String objectKey =
                s3ObjectKeyGenerator.generateAttemptObjectKey(
                        report,
                        claimToken
                );

        s3StorageService.uploadReport(
                objectKey,
                pdfBytes
        );

        boolean generated =
                reportStatusService.markReportGenerated(
                        reportId,
                        claimToken,
                        objectKey,
                        (long) pdfBytes.length
                );

        if (!generated) {

            log.warn(
                    "PDF uploaded but report completion rejected. "
                            + "Report ID: {}, Object key: {}",
                    reportId,
                    objectKey
            );

            return;
        }

        log.info(
                "Report generation completed successfully. "
                        + "Report ID: {}, Execution ID: {}, "
                        + "File size: {} bytes",
                reportId,
                executionId,
                pdfBytes.length
        );
    }

    private boolean verifyOwnership(
            Long reportId,
            String claimToken
    ) {

        boolean owned = reportStatusService.getOwnedReport(
                reportId,
                claimToken
        ).isPresent();

        if (!owned) {

            log.warn(
                    "Report processing stopped due to lost ownership. "
                            + "Report ID: {}",
                    reportId
            );
        }

        return owned;
    }
}