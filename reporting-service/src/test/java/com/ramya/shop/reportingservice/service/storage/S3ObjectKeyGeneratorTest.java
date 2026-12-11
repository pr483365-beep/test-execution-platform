package com.ramya.shop.reportingservice.service.storage;

import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.enums.ReportType;
import com.ramya.shop.reportingservice.exception.ReportStorageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

import static org.junit.jupiter.api.Assertions.*;

class S3ObjectKeyGeneratorTest {

    private S3ObjectKeyGenerator objectKeyGenerator;

    private static final String CLAIM_TOKEN_A =
            "550e8400-e29b-41d4-a716-446655440001";

    private static final String CLAIM_TOKEN_B =
            "550e8400-e29b-41d4-a716-446655440002";

    @BeforeEach
    void setUp() {
        objectKeyGenerator = new S3ObjectKeyGenerator();
    }

    @Test
    void shouldGenerateSummaryReportObjectKey() {

        ExecutionReport report =
                createReport(101L, ReportType.SUMMARY, 1);

        String objectKey =
                objectKeyGenerator.generateObjectKey(report);

        assertEquals(
                "executions/reports/101/summary/report-v1.pdf",
                objectKey
        );
    }

    @Test
    void shouldGenerateDetailedReportObjectKey() {

        ExecutionReport report =
                createReport(101L, ReportType.DETAILED, 1);

        String objectKey =
                objectKeyGenerator.generateObjectKey(report);

        assertEquals(
                "executions/reports/101/detailed/report-v1.pdf",
                objectKey
        );
    }

    @Test
    void shouldGenerateDifferentKeysForDifferentVersions() {

        ExecutionReport firstReport =
                createReport(101L, ReportType.DETAILED, 1);

        ExecutionReport secondReport =
                createReport(101L, ReportType.DETAILED, 2);

        String firstKey =
                objectKeyGenerator.generateObjectKey(firstReport);

        String secondKey =
                objectKeyGenerator.generateObjectKey(secondReport);

        assertNotEquals(firstKey, secondKey);

        assertEquals(
                "executions/reports/101/detailed/report-v2.pdf",
                secondKey
        );
    }

    @Test
    void shouldGenerateSameKeyForSameReportMetadata() {

        ExecutionReport firstReport =
                createReport(101L, ReportType.DETAILED, 1);

        ExecutionReport secondReport =
                createReport(101L, ReportType.DETAILED, 1);

        assertEquals(
                objectKeyGenerator.generateObjectKey(firstReport),
                objectKeyGenerator.generateObjectKey(secondReport)
        );
    }

    @Test
    void shouldThrowExceptionWhenReportIsNull() {

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> objectKeyGenerator.generateObjectKey(null)
        );

        assertEquals(
                "Report metadata must not be null",
                exception.getMessage()
        );
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L})
    void shouldThrowExceptionForInvalidExecutionId(
            Long executionId) {

        ExecutionReport report =
                createReport(executionId, ReportType.DETAILED, 1);

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> objectKeyGenerator.generateObjectKey(report)
        );

        assertEquals(
                "Valid execution ID is required",
                exception.getMessage()
        );
    }

    @Test
    void shouldThrowExceptionWhenReportTypeIsNull() {

        ExecutionReport report =
                createReport(101L, null, 1);

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> objectKeyGenerator.generateObjectKey(report)
        );

        assertEquals(
                "Report type must not be null",
                exception.getMessage()
        );
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0, -1})
    void shouldThrowExceptionForInvalidVersion(
            Integer version) {

        ExecutionReport report =
                createReport(101L, ReportType.DETAILED, version);

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> objectKeyGenerator.generateObjectKey(report)
        );

        assertEquals(
                "Valid report version is required",
                exception.getMessage()
        );
    }

    private ExecutionReport createReport(
            Long executionId,
            ReportType reportType,
            Integer version) {

        ExecutionReport report = new ExecutionReport();

        report.setExecutionId(executionId);
        report.setReportType(reportType);
        report.setVersion(version);

        return report;
    }

    @Test
    void shouldGenerateAttemptObjectKeyForDetailedReport() {

        ExecutionReport report = new ExecutionReport();

        report.setExecutionId(101L);
        report.setReportType(ReportType.DETAILED);
        report.setVersion(1);

        String objectKey =
                objectKeyGenerator.generateAttemptObjectKey(
                        report,
                        CLAIM_TOKEN_A
                );

        assertEquals(
                "executions/101/detailed/report-v1/attempt-"
                        + CLAIM_TOKEN_A + ".pdf",
                objectKey
        );
    }

    @Test
    void shouldGenerateAttemptObjectKeyForSummaryReport() {

        ExecutionReport report = new ExecutionReport();

        report.setExecutionId(102L);
        report.setReportType(ReportType.SUMMARY);
        report.setVersion(2);

        String objectKey =
                objectKeyGenerator.generateAttemptObjectKey(
                        report,
                        CLAIM_TOKEN_A
                );

        assertEquals(
                "executions/102/summary/report-v2/attempt-"
                        + CLAIM_TOKEN_A + ".pdf",
                objectKey
        );
    }

    @Test
    void shouldGenerateDifferentObjectKeysForDifferentAttempts() {

        ExecutionReport report = new ExecutionReport();

        report.setExecutionId(101L);
        report.setReportType(ReportType.DETAILED);
        report.setVersion(1);

        String firstObjectKey =
                objectKeyGenerator.generateAttemptObjectKey(
                        report,
                        CLAIM_TOKEN_A
                );

        String secondObjectKey =
                objectKeyGenerator.generateAttemptObjectKey(
                        report,
                        CLAIM_TOKEN_B
                );

        assertNotEquals(firstObjectKey, secondObjectKey);
    }

    @Test
    void shouldGenerateSameObjectKeyForSameAttempt() {

        ExecutionReport report = new ExecutionReport();

        report.setExecutionId(101L);
        report.setReportType(ReportType.DETAILED);
        report.setVersion(1);

        String firstObjectKey =
                objectKeyGenerator.generateAttemptObjectKey(
                        report,
                        CLAIM_TOKEN_A
                );

        String secondObjectKey =
                objectKeyGenerator.generateAttemptObjectKey(
                        report,
                        CLAIM_TOKEN_A
                );

        assertEquals(firstObjectKey, secondObjectKey);
    }

    @Test
    void shouldThrowExceptionWhenAttemptReportIsNull() {

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> objectKeyGenerator.generateAttemptObjectKey(
                        null,
                        CLAIM_TOKEN_A
                )
        );

        assertEquals(
                "Report metadata must not be null",
                exception.getMessage()
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void shouldThrowExceptionWhenClaimTokenIsBlank(
            String claimToken
    ) {

        ExecutionReport report = new ExecutionReport();

        report.setExecutionId(101L);
        report.setReportType(ReportType.DETAILED);
        report.setVersion(1);

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> objectKeyGenerator.generateAttemptObjectKey(
                        report,
                        claimToken
                )
        );

        assertEquals(
                "Claim token must not be blank",
                exception.getMessage()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "invalid-token",
            "../report.pdf",
            "550e8400-e29b-41d4-a716",
            "550E8400-E29B-41D4-A716-446655440001",
            "1-1-1-1-1"
    })
    void shouldThrowExceptionForInvalidClaimToken(
            String claimToken
    ) {

        ExecutionReport report = new ExecutionReport();

        report.setExecutionId(101L);
        report.setReportType(ReportType.DETAILED);
        report.setVersion(1);

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> objectKeyGenerator.generateAttemptObjectKey(
                        report,
                        claimToken
                )
        );

        assertEquals(
                "Invalid claim token format",
                exception.getMessage()
        );

        assertInstanceOf(
                IllegalArgumentException.class,
                exception.getCause()
        );
    }


}