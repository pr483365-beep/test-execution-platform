package com.ramya.shop.reportingservice.service;

import com.ramya.shop.reportingservice.config.ReportWorkerProperties;
import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.enums.*;
import com.ramya.shop.reportingservice.event.ReportGeneratedEvent;
import com.ramya.shop.reportingservice.exception.ReportStorageException;
import com.ramya.shop.reportingservice.repository.ExecutionReportRepository;
import com.ramya.shop.reportingservice.retry.RetryBackoffCalculator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportStatusService {

    private final ExecutionReportRepository executionReportRepository;

    private final ReportWorkerProperties workerProperties;

    private final RetryBackoffCalculator retryBackoffCalculator;

    private final ApplicationEventPublisher applicationEventPublisher;

    private static final int MAX_ERROR_MESSAGE_LENGTH = 2000;

    @Transactional
    public Optional<String> claimReport(Long reportId) {

        String claimToken = UUID.randomUUID().toString();

        LocalDateTime currentTime = LocalDateTime.now(ZoneOffset.UTC);

        LocalDateTime leaseExpiresAt = currentTime.plusSeconds(
                workerProperties.getLeaseDurationSeconds()
        );

        int updatedRows = executionReportRepository.claimReport(
                reportId,
                ReportStatus.PENDING,
                ReportStatus.GENERATING,
                claimToken,
                currentTime,
                leaseExpiresAt
        );

        if (updatedRows == 0) {

            log.debug(
                    "Report could not be claimed. Report ID: {}",
                    reportId
            );

            return Optional.empty();
        }

        log.info(
                "Report claimed successfully. Report ID: {}, Lease expires at UTC: {}",
                reportId,
                leaseExpiresAt
        );

        return Optional.of(claimToken);
    }

    @Transactional(readOnly = true)
    public Optional<ExecutionReport> getOwnedReport(
            Long reportId,
            String claimToken) {

        LocalDateTime currentTime =
                LocalDateTime.now(ZoneOffset.UTC);

        return executionReportRepository
                .findByIdAndStatusAndClaimToken(
                        reportId,
                        ReportStatus.GENERATING,
                        claimToken
                )
                .filter(report ->
                        report.getLeaseExpiresAt() != null
                                && report.getLeaseExpiresAt()
                                .isAfter(currentTime)
                );
    }

    @Transactional
    public boolean renewLease(
            Long reportId,
            String claimToken
    ) {

        LocalDateTime currentTime =
                LocalDateTime.now(ZoneOffset.UTC);

        LocalDateTime newLeaseExpiresAt =
                currentTime.plusSeconds(
                        workerProperties.getLeaseDurationSeconds()
                );

        int updatedRows = executionReportRepository.renewLease(
                reportId,
                ReportStatus.GENERATING,
                claimToken,
                currentTime,
                newLeaseExpiresAt
        );

        if (updatedRows == 0) {

            log.debug(
                    "Report lease was not extended. Report ID: {}",
                    reportId
            );

            return false;
        }

        log.debug(
                "Report lease renewed. Report ID: {}, "
                        + "New expiry UTC: {}",
                reportId,
                newLeaseExpiresAt
        );

        return true;
    }

    @Transactional
    public boolean markReportGenerated(
            Long reportId,
            String claimToken,
            String objectKey,
            Long fileSize
    ) {

        if (!StringUtils.hasText(objectKey)) {
            throw new IllegalArgumentException(
                    "Report object key must not be blank"
            );
        }

        if (fileSize == null || fileSize <= 0) {
            throw new IllegalArgumentException(
                    "Report file size must be greater than zero"
            );
        }

        LocalDateTime generatedAt =
                LocalDateTime.now(ZoneOffset.UTC);

        int updatedRows =
                executionReportRepository.markReportGenerated(
                        reportId,
                        ReportStatus.GENERATING,
                        ReportStatus.GENERATED,
                        claimToken,
                        objectKey,
                        fileSize,
                        generatedAt
                );

        if (updatedRows == 0) {

            log.warn(
                    "Report completion rejected. Report ID: {}",
                    reportId
            );

            return false;
        }

        log.info(
                "Report marked as generated. Report ID: {}, "
                        + "Object key: {}, File size: {} bytes",
                reportId,
                objectKey,
                fileSize
        );
        publishReportGeneratedEvent(reportId);
        return true;
    }

    private void publishReportGeneratedEvent(Long reportId) {

        ExecutionReport report =
                executionReportRepository.findById(reportId)
                        .orElseThrow(() ->
                                new IllegalStateException(
                                        "Generated report not found: "
                                                + reportId
                                )
                        );

        if (report.getStatus() != ReportStatus.GENERATED) {

            return;
        }

        if (report.getGenerationType()
                != ReportGenerationType.AUTOMATIC) {

            return;
        }

        if (report.getReportType() != ReportType.SUMMARY) {

            return;
        }

        ReportGeneratedEvent event =
                new ReportGeneratedEvent(

                        UUID.randomUUID().toString(),

                        report.getId(),

                        report.getExecutionId(),

                        report.getExecutionRevision(),

                        report.getReportName(),

                        report.getReportType().name(),

                        report.getGenerationType().name(),

                        report.getRequestedBy(),

                        report.getFileSize(),

                        report.getGeneratedAt().toString()
                );

        applicationEventPublisher.publishEvent(event);

        log.info(
                "Report generated application event created. " +
                        "Report ID: {}, Execution ID: {}",
                report.getId(),
                report.getExecutionId()
        );
    }

    @Transactional
    public boolean markReportFailed(
            Long reportId,
            String claimToken,
            String errorMessage
    ) {

        String sanitizedErrorMessage =
                sanitizeErrorMessage(errorMessage);

        LocalDateTime failedAt =
                LocalDateTime.now(ZoneOffset.UTC);

        int updatedRows =
                executionReportRepository.markReportFailed(
                        reportId,
                        ReportStatus.GENERATING,
                        ReportStatus.FAILED,
                        claimToken,
                        sanitizedErrorMessage,
                        failedAt
                );

        if (updatedRows == 0) {

            log.warn(
                    "Report failure update rejected. Report ID: {}",
                    reportId
            );

            return false;
        }

        log.warn(
                "Report marked as failed. Report ID: {}",
                reportId
        );

        return true;
    }

    private String sanitizeErrorMessage(String errorMessage) {

        if (!StringUtils.hasText(errorMessage)) {
            return "Report generation failed";
        }

        String sanitizedMessage = errorMessage.trim();

        if (sanitizedMessage.length() > MAX_ERROR_MESSAGE_LENGTH) {

            sanitizedMessage = sanitizedMessage.substring(
                    0,
                    MAX_ERROR_MESSAGE_LENGTH
            );
        }

        return sanitizedMessage;
    }

    @Transactional
    public ReportRecoveryResult recoverExpiredReport(Long reportId) {

        LocalDateTime currentTime =
                LocalDateTime.now(ZoneOffset.UTC);

        int maxRetries = workerProperties.getMaxRetries();

        Optional<ExecutionReport> reportOptional =
                executionReportRepository.findById(reportId);

        if (reportOptional.isEmpty()) {

            log.debug(
                    "Report recovery skipped. Report not found. Report ID: {}",
                    reportId
            );

            return ReportRecoveryResult.SKIPPED;
        }

        ExecutionReport report = reportOptional.get();

        if (report.getStatus() != ReportStatus.GENERATING
                || report.getLeaseExpiresAt() == null
                || report.getLeaseExpiresAt().isAfter(currentTime)) {

            log.debug(
                    "Report is not eligible for lease recovery. Report ID: {}",
                    reportId
            );

            return ReportRecoveryResult.SKIPPED;
        }

        int currentRetryCount = report.getRetryCount();

        if (currentRetryCount < maxRetries) {

            int nextRetryNumber = currentRetryCount + 1;

            LocalDateTime nextRetryAt =
                    retryBackoffCalculator.calculateNextRetryAt(
                            currentTime,
                            nextRetryNumber
                    );

            int recoveredRows =
                    executionReportRepository.recoverExpiredReport(
                            reportId,
                            ReportStatus.GENERATING,
                            ReportStatus.PENDING,
                            currentTime,
                            maxRetries,
                            currentRetryCount,
                            nextRetryAt,
                            "Report generation lease expired"
                    );

            if (recoveredRows == 1) {

                log.warn(
                        "Expired report requeued. Report ID: {}, Retry: {}/{}, Next retry at UTC: {}",
                        reportId,
                        nextRetryNumber,
                        maxRetries,
                        nextRetryAt
                );

                return ReportRecoveryResult.REQUEUED;
            }

        } else {

            int failedRows =
                    executionReportRepository.failExpiredReport(
                            reportId,
                            ReportStatus.GENERATING,
                            ReportStatus.FAILED,
                            "Report generation lease expired and maximum retries reached",
                            currentTime,
                            maxRetries
                    );

            if (failedRows == 1) {

                log.warn(
                        "Expired report marked as failed. Maximum retries reached. Report ID: {}",
                        reportId
                );

                return ReportRecoveryResult.FAILED;
            }
        }

        log.debug(
                "Expired report recovery skipped. Report ID: {}",
                reportId
        );

        return ReportRecoveryResult.SKIPPED;
    }

    public String generateAttemptObjectKey(
            ExecutionReport report,
            String claimToken
    ) {

        validateReport(report);
        validateClaimToken(claimToken);

        return String.format(
                Locale.ROOT,
                "executions/%d/%s/report-v%d/attempt-%s.pdf",
                report.getExecutionId(),
                report.getReportType()
                        .name()
                        .toLowerCase(Locale.ROOT),
                report.getVersion(),
                claimToken
        );
    }

    private void validateClaimToken(String claimToken) {

        if (!StringUtils.hasText(claimToken)) {
            throw new ReportStorageException(
                    "Claim token must not be blank"
            );
        }

        try {

            UUID uuid = UUID.fromString(claimToken);

            if (!uuid.toString().equals(claimToken)) {
                throw new IllegalArgumentException(
                        "Non-canonical UUID"
                );
            }

        } catch (IllegalArgumentException exception) {

            throw new ReportStorageException(
                    "Invalid claim token format",
                    exception
            );
        }
    }

    private void validateReport(ExecutionReport report) {

        if (report == null) {
            throw new ReportStorageException(
                    "Report metadata must not be null"
            );
        }

        if (report.getExecutionId() == null
                || report.getExecutionId() <= 0) {

            throw new ReportStorageException(
                    "Valid execution ID is required"
            );
        }

        if (report.getReportType() == null) {
            throw new ReportStorageException(
                    "Report type must not be null"
            );
        }

        if (report.getVersion() == null
                || report.getVersion() <= 0) {

            throw new ReportStorageException(
                    "Valid report version is required"
            );
        }
    }

    @Transactional
    public ReportRetryResult scheduleReportRetry(
            Long reportId,
            String claimToken,
            String errorMessage
    ) {

        LocalDateTime currentTime =
                LocalDateTime.now(ZoneOffset.UTC);

        int maxRetries = workerProperties.getMaxRetries();

        Optional<ExecutionReport> reportOptional =
                executionReportRepository
                        .findByIdAndStatusAndClaimToken(
                                reportId,
                                ReportStatus.GENERATING,
                                claimToken
                        );

        if (reportOptional.isEmpty()) {

            log.warn(
                    "Retry scheduling skipped due to lost ownership. Report ID: {}",
                    reportId
            );

            return ReportRetryResult.OWNERSHIP_LOST;
        }

        ExecutionReport report = reportOptional.get();

        if (report.getLeaseExpiresAt() == null
                || !report.getLeaseExpiresAt().isAfter(currentTime)) {

            log.warn(
                    "Retry scheduling skipped due to expired lease. Report ID: {}",
                    reportId
            );

            return ReportRetryResult.OWNERSHIP_LOST;
        }

        int currentRetryCount = report.getRetryCount();

        if (currentRetryCount >= maxRetries) {

            log.warn(
                    "Automatic retry budget exhausted. Report ID: {}, Retry count: {}",
                    reportId,
                    currentRetryCount
            );

            return ReportRetryResult.EXHAUSTED;
        }

        int nextRetryNumber = currentRetryCount + 1;

        LocalDateTime nextRetryAt =
                retryBackoffCalculator.calculateNextRetryAt(
                        currentTime,
                        nextRetryNumber
                );

        String sanitizedErrorMessage =
                sanitizeErrorMessage(errorMessage);

        int updatedRows =
                executionReportRepository.scheduleReportRetry(
                        reportId,
                        ReportStatus.GENERATING,
                        ReportStatus.PENDING,
                        claimToken,
                        currentRetryCount,
                        maxRetries,
                        nextRetryAt,
                        sanitizedErrorMessage,
                        currentTime
                );

        if (updatedRows == 0) {

            log.warn(
                    "Atomic retry scheduling rejected. Report ID: {}",
                    reportId
            );

            return ReportRetryResult.REJECTED;
        }

        log.info(
                "Report retry scheduled successfully. Report ID: {}, Retry: {}/{}, Next retry at UTC: {}",
                reportId,
                nextRetryNumber,
                maxRetries,
                nextRetryAt
        );

        return ReportRetryResult.SCHEDULED;
    }
}