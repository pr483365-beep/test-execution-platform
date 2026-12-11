package com.ramya.shop.reportingservice.service.storage;

import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.exception.ReportStorageException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.UUID;

@Component
public class S3ObjectKeyGenerator {

    public String generateObjectKey(ExecutionReport report) {

        validateReport(report);

        return String.format(
                Locale.ROOT,
                "executions/reports/%d/%s/report-v%d.pdf",
                report.getExecutionId(),
                report.getReportType().name()
                        .toLowerCase(Locale.ROOT),
                report.getVersion()
        );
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
}