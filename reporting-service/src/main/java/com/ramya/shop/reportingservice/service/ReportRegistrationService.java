package com.ramya.shop.reportingservice.service;

import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.enums.ReportType;
import com.ramya.shop.reportingservice.enums.ReportStatus;
import com.ramya.shop.reportingservice.enums.ReportGenerationType;
import com.ramya.shop.reportingservice.repository.ExecutionReportRepository;
import com.ramya.shop.reportingservice.dto.execution.TestExecutionResponse;
import com.ramya.shop.reportingservice.event.ReportRegisteredEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportRegistrationService {

    private final ExecutionReportRepository executionReportRepository;

    private final ApplicationEventPublisher applicationEventPublisher;

    private ExecutionReport createReport(
            TestExecutionResponse execution,
            ReportType reportType,
            ReportGenerationType generationType,
            Long requestedBy,
            String sourceEventId) {

        Integer latestVersion =
                executionReportRepository.findLatestVersion(
                        execution.getId(),
                        reportType
                );

        Integer nextVersion = latestVersion + 1;

        ExecutionReport report = new ExecutionReport();

        report.setExecutionId(execution.getId());

        report.setExecutionRevision(
                execution.getExecutionRevision()
        );

        report.setReportType(reportType);

        report.setGenerationType(generationType);

        report.setStatus(ReportStatus.PENDING);

        report.setVersion(nextVersion);

        report.setReportName(
                generateReportName(
                        execution.getExecutionName(),
                        execution.getId(),
                        reportType,
                        nextVersion
                )
        );

        report.setRequestedBy(requestedBy);

        report.setSourceEventId(sourceEventId);

        report.setRetryCount(0);

        return executionReportRepository.saveAndFlush(report);
    }

    private ExecutionReport handleExistingReport(
            ExecutionReport report,
            ReportGenerationType incomingGenerationType
    ) {

        if (report.getStatus() != ReportStatus.FAILED) {

            return report;
        }

        if (incomingGenerationType != ReportGenerationType.MANUAL) {

            log.info(
                    "Automatic request ignored for failed report. Report ID: {}",
                    report.getId()
            );

            return report;
        }

        report.setStatus(ReportStatus.PENDING);

        report.setRetryCount(0);

        report.setNextRetryAt(null);

        report.setErrorMessage(null);

        report.setClaimToken(null);

        report.setLeaseExpiresAt(null);

        report.setGenerationStartedAt(null);

        report.setS3ObjectKey(null);

        report.setFileSize(null);

        report.setGeneratedAt(null);

        ExecutionReport updatedReport =
                executionReportRepository.saveAndFlush(report);

        log.info(
                "Manual report retry accepted. Report ID: {}, Version: {}",
                updatedReport.getId(),
                updatedReport.getVersion()
        );

        return updatedReport;
    }

    @Transactional
    public ExecutionReport registerOrReuseReport(
            TestExecutionResponse execution,
            ReportType reportType,
            ReportGenerationType generationType,
            Long requestedBy,
            String sourceEventId
    ) {

        Optional<ExecutionReport> existingReport =
                executionReportRepository.findReportForUpdate(
                        execution.getId(),
                        reportType,
                        execution.getExecutionRevision()
                );

        ExecutionReport report;

        if (existingReport.isPresent()) {

            report = handleExistingReport(
                    existingReport.get(),
                    generationType
            );

        } else {

            report = createReport(
                    execution,
                    reportType,
                    generationType,
                    requestedBy,
                    sourceEventId
            );
        }

        LocalDateTime currentTime =
                LocalDateTime.now(ZoneOffset.UTC);

        if (report.getStatus() == ReportStatus.PENDING
                && (report.getNextRetryAt() == null
                || !report.getNextRetryAt().isAfter(currentTime))) {

            applicationEventPublisher.publishEvent(
                    new ReportRegisteredEvent(report.getId())
            );
        }

        return report;
    }

    private String generateReportName(
            String executionName,
            Long executionId,
            ReportType reportType,
            Integer version
    ) {

        String sanitizedExecutionName =
                sanitizeExecutionName(executionName);

        return String.format(
                Locale.ROOT,
                "%s_%d_%s_v%d.pdf",
                sanitizedExecutionName,
                executionId,
                reportType.name(),
                version
        );
    }

    private String sanitizeExecutionName(String executionName) {

        if (!StringUtils.hasText(executionName)) {
            return "Execution";
        }

        String sanitizedName = executionName.trim()
                .replaceAll("[^a-zA-Z0-9_-]+", "_")
                .replaceAll("^_+|_+$", "");

        if (!StringUtils.hasText(sanitizedName)) {
            return "Execution";
        }

        if (sanitizedName.length() > 150) {
            sanitizedName = sanitizedName.substring(0, 150);
        }

        return sanitizedName;
    }


}