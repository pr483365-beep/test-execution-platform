package com.ramya.shop.reportingservice.repository;

import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.enums.ReportStatus;
import com.ramya.shop.reportingservice.enums.ReportType;
import com.ramya.shop.reportingservice.enums.ReportGenerationType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@ActiveProfiles("repository-test")
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class ExecutionReportRepositoryIT {

    @Autowired
    private ExecutionReportRepository executionReportRepository;

    private LocalDateTime currentTime;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void setUp() {

        currentTime = LocalDateTime.of(
                2026, 12, 8,
                10, 0, 0
        );
    }

    private ExecutionReport createReport(
            Long executionId,
            ReportStatus status,
            LocalDateTime nextRetryAt
    ) {

        ExecutionReport report = new ExecutionReport();

        report.setExecutionId(executionId);
        report.setExecutionRevision(1L);
        report.setReportName(
                "Execution_" + executionId + "_v1.pdf"
        );

        report.setReportType(ReportType.DETAILED);
        report.setGenerationType(
                ReportGenerationType.MANUAL
        );

        report.setStatus(status);
        report.setVersion(1);
        report.setRequestedBy(10L);
        report.setRetryCount(0);
        report.setNextRetryAt(nextRetryAt);

        return executionReportRepository.saveAndFlush(report);
    }

    @Test
    void shouldFindPendingReportWithoutRetryTimestamp() {

        ExecutionReport report = createReport(
                101L,
                ReportStatus.PENDING,
                null
        );

        List<Long> pendingReportIds =
                executionReportRepository.findPendingReportIds(
                        ReportStatus.PENDING,
                        currentTime,
                        PageRequest.of(0, 10)
                );

        assertEquals(1, pendingReportIds.size());

        assertTrue(
                pendingReportIds.contains(report.getId())
        );
    }

    @Test
    void shouldFindPendingReportWhenRetryTimestampHasPassed() {

        ExecutionReport report = createReport(
                101L,
                ReportStatus.PENDING,
                currentTime.minusSeconds(10)
        );

        List<Long> pendingReportIds =
                executionReportRepository.findPendingReportIds(
                        ReportStatus.PENDING,
                        currentTime,
                        PageRequest.of(0, 10)
                );

        assertEquals(1, pendingReportIds.size());

        assertTrue(
                pendingReportIds.contains(report.getId())
        );
    }

    @Test
    void shouldExcludePendingReportWithFutureRetryTimestamp() {

        createReport(
                101L,
                ReportStatus.PENDING,
                currentTime.plusSeconds(10)
        );

        List<Long> pendingReportIds =
                executionReportRepository.findPendingReportIds(
                        ReportStatus.PENDING,
                        currentTime,
                        PageRequest.of(0, 10)
                );

        assertTrue(pendingReportIds.isEmpty());
    }

    @Test
    void shouldFindPendingReportAtExactRetryTimestamp() {

        ExecutionReport report = createReport(
                101L,
                ReportStatus.PENDING,
                currentTime
        );

        List<Long> pendingReportIds =
                executionReportRepository.findPendingReportIds(
                        ReportStatus.PENDING,
                        currentTime,
                        PageRequest.of(0, 10)
                );

        assertEquals(1, pendingReportIds.size());

        assertTrue(
                pendingReportIds.contains(report.getId())
        );
    }

    @Test
    void shouldFindOnlyEligiblePendingReports() {

        ExecutionReport initialReport = createReport(
                101L,
                ReportStatus.PENDING,
                null
        );

        ExecutionReport eligibleRetryReport = createReport(
                102L,
                ReportStatus.PENDING,
                currentTime.minusSeconds(10)
        );

        createReport(
                103L,
                ReportStatus.PENDING,
                currentTime.plusSeconds(10)
        );

        createReport(
                104L,
                ReportStatus.GENERATING,
                null
        );

        createReport(
                105L,
                ReportStatus.GENERATED,
                null
        );

        createReport(
                106L,
                ReportStatus.FAILED,
                null
        );

        List<Long> pendingReportIds =
                executionReportRepository.findPendingReportIds(
                        ReportStatus.PENDING,
                        currentTime,
                        PageRequest.of(0, 10)
                );

        assertEquals(2, pendingReportIds.size());

        assertTrue(
                pendingReportIds.contains(initialReport.getId())
        );

        assertTrue(
                pendingReportIds.contains(
                        eligibleRetryReport.getId()
                )
        );
    }

    private int claimReport(Long reportId, String claimToken) {

        return executionReportRepository.claimReport(
                reportId,
                ReportStatus.PENDING,
                ReportStatus.GENERATING,
                claimToken,
                currentTime,
                currentTime.plusSeconds(300)
        );
    }

    private ExecutionReport getReport(Long reportId) {

        return executionReportRepository.findById(reportId)
                .orElseThrow();
    }

    @Test
    void shouldClaimPendingReportWithoutRetryTimestamp() {

        ExecutionReport report = createReport(
                101L,
                ReportStatus.PENDING,
                null
        );

        String claimToken = UUID.randomUUID().toString();

        int updatedRows = claimReport(
                report.getId(),
                claimToken
        );

        assertEquals(1, updatedRows);

        ExecutionReport updatedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.GENERATING,
                        updatedReport.getStatus()
                ),
                () -> assertEquals(
                        claimToken,
                        updatedReport.getClaimToken()
                ),
                () -> assertEquals(
                        currentTime,
                        updatedReport.getGenerationStartedAt()
                ),
                () -> assertEquals(
                        currentTime.plusSeconds(300),
                        updatedReport.getLeaseExpiresAt()
                ),
                () -> assertEquals(
                        currentTime,
                        updatedReport.getUpdatedAt()
                ),
                () -> assertNull(
                        updatedReport.getNextRetryAt()
                ),
                () -> assertEquals(
                        0,
                        updatedReport.getRetryCount()
                )
        );
    }

    @Test
    void shouldRejectClaimBeforeRetryTimestamp() {

        LocalDateTime nextRetryAt =
                currentTime.plusSeconds(10);

        ExecutionReport report = createReport(
                101L,
                ReportStatus.PENDING,
                nextRetryAt
        );

        String claimToken = UUID.randomUUID().toString();

        int updatedRows = claimReport(
                report.getId(),
                claimToken
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.PENDING,
                        unchangedReport.getStatus()
                ),
                () -> assertEquals(
                        nextRetryAt,
                        unchangedReport.getNextRetryAt()
                ),
                () -> assertNull(
                        unchangedReport.getClaimToken()
                ),
                () -> assertNull(
                        unchangedReport.getLeaseExpiresAt()
                ),
                () -> assertNull(
                        unchangedReport.getGenerationStartedAt()
                ),
                () -> assertEquals(
                        0,
                        unchangedReport.getRetryCount()
                )
        );
    }

    @Test
    void shouldClaimReportAtExactRetryTimestamp() {

        ExecutionReport report = createReport(
                101L,
                ReportStatus.PENDING,
                currentTime
        );

        String claimToken = UUID.randomUUID().toString();

        int updatedRows = claimReport(
                report.getId(),
                claimToken
        );

        assertEquals(1, updatedRows);

        ExecutionReport updatedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.GENERATING,
                        updatedReport.getStatus()
                ),
                () -> assertEquals(
                        claimToken,
                        updatedReport.getClaimToken()
                ),
                () -> assertNull(
                        updatedReport.getNextRetryAt()
                )
        );
    }

    @Test
    void shouldClaimReportAfterRetryTimestamp() {

        ExecutionReport report = createReport(
                101L,
                ReportStatus.PENDING,
                currentTime.minusSeconds(10)
        );

        report.setRetryCount(1);

        executionReportRepository.saveAndFlush(report);

        String claimToken = UUID.randomUUID().toString();

        int updatedRows = claimReport(
                report.getId(),
                claimToken
        );

        assertEquals(1, updatedRows);

        ExecutionReport updatedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.GENERATING,
                        updatedReport.getStatus()
                ),
                () -> assertEquals(
                        claimToken,
                        updatedReport.getClaimToken()
                ),
                () -> assertNull(
                        updatedReport.getNextRetryAt()
                ),
                () -> assertEquals(
                        1,
                        updatedReport.getRetryCount()
                )
        );
    }

    @Test
    void shouldPreventDuplicateReportClaim() {

        ExecutionReport report = createReport(
                101L,
                ReportStatus.PENDING,
                null
        );

        String firstClaimToken =
                UUID.randomUUID().toString();

        String secondClaimToken =
                UUID.randomUUID().toString();

        int firstClaimResult = claimReport(
                report.getId(),
                firstClaimToken
        );

        int secondClaimResult = claimReport(
                report.getId(),
                secondClaimToken
        );

        assertEquals(1, firstClaimResult);
        assertEquals(0, secondClaimResult);

        ExecutionReport updatedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.GENERATING,
                        updatedReport.getStatus()
                ),
                () -> assertEquals(
                        firstClaimToken,
                        updatedReport.getClaimToken()
                ),
                () -> assertNotEquals(
                        secondClaimToken,
                        updatedReport.getClaimToken()
                ),
                () -> assertEquals(
                        currentTime.plusSeconds(300),
                        updatedReport.getLeaseExpiresAt()
                )
        );
    }

    @Test
    void shouldRejectClaimForGeneratedReport() {

        ExecutionReport report = createReport(
                101L,
                ReportStatus.GENERATED,
                null
        );

        int updatedRows = claimReport(
                report.getId(),
                UUID.randomUUID().toString()
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.GENERATED,
                        unchangedReport.getStatus()
                ),
                () -> assertNull(
                        unchangedReport.getClaimToken()
                ),
                () -> assertNull(
                        unchangedReport.getLeaseExpiresAt()
                )
        );
    }

    @Test
    void shouldRejectClaimForFailedReport() {

        ExecutionReport report = createReport(
                101L,
                ReportStatus.FAILED,
                null
        );

        int updatedRows = claimReport(
                report.getId(),
                UUID.randomUUID().toString()
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.FAILED,
                        unchangedReport.getStatus()
                ),
                () -> assertNull(
                        unchangedReport.getClaimToken()
                ),
                () -> assertNull(
                        unchangedReport.getLeaseExpiresAt()
                )
        );
    }

    @Test
    void shouldClaimPendingReportAtMaximumRetryCount() {

        ExecutionReport report = createReport(
                101L,
                ReportStatus.PENDING,
                currentTime
        );

        report.setRetryCount(3);

        executionReportRepository.saveAndFlush(report);

        String claimToken = UUID.randomUUID().toString();

        int updatedRows = claimReport(
                report.getId(),
                claimToken
        );

        assertEquals(1, updatedRows);

        ExecutionReport updatedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.GENERATING,
                        updatedReport.getStatus()
                ),
                () -> assertEquals(
                        3,
                        updatedReport.getRetryCount()
                ),
                () -> assertEquals(
                        claimToken,
                        updatedReport.getClaimToken()
                ),
                () -> assertNull(
                        updatedReport.getNextRetryAt()
                )
        );
    }

    private ExecutionReport createGeneratingReport(
            int retryCount,
            LocalDateTime leaseExpiresAt
    ) {

        ExecutionReport report = createReport(
                101L,
                ReportStatus.GENERATING,
                null
        );

        report.setRetryCount(retryCount);
        report.setClaimToken(UUID.randomUUID().toString());

        report.setGenerationStartedAt(
                currentTime.minusSeconds(300)
        );

        report.setLeaseExpiresAt(leaseExpiresAt);

        return executionReportRepository.saveAndFlush(report);
    }

    private int scheduleRetry(
            Long reportId,
            String claimToken,
            int expectedRetryCount,
            int maxRetries,
            LocalDateTime nextRetryAt
    ) {

        return executionReportRepository.scheduleReportRetry(
                reportId,
                ReportStatus.GENERATING,
                ReportStatus.PENDING,
                claimToken,
                expectedRetryCount,
                maxRetries,
                nextRetryAt,
                "Temporary report generation failure",
                currentTime
        );
    }

    private int markGenerated(
            Long reportId,
            String claimToken
    ) {

        return executionReportRepository.markReportGenerated(
                reportId,
                ReportStatus.GENERATING,
                ReportStatus.GENERATED,
                claimToken,
                "executions/101/detailed/report-v1/test.pdf",
                2048L,
                currentTime
        );
    }

    private int markFailed(
            Long reportId,
            String claimToken
    ) {

        return executionReportRepository.markReportFailed(
                reportId,
                ReportStatus.GENERATING,
                ReportStatus.FAILED,
                claimToken,
                "Report generation failed",
                currentTime
        );
    }

    private int recoverExpired(
            Long reportId,
            int expectedRetryCount,
            int maxRetries,
            LocalDateTime nextRetryAt
    ) {

        return executionReportRepository.recoverExpiredReport(
                reportId,
                ReportStatus.GENERATING,
                ReportStatus.PENDING,
                currentTime,
                maxRetries,
                expectedRetryCount,
                nextRetryAt,
                "Report generation lease expired"
        );
    }

    private int failExpired(
            Long reportId,
            int maxRetries
    ) {

        return executionReportRepository.failExpiredReport(
                reportId,
                ReportStatus.GENERATING,
                ReportStatus.FAILED,
                "Report generation lease expired and maximum retries reached",
                currentTime,
                maxRetries
        );
    }

    @Test
    void shouldScheduleReportRetrySuccessfully() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime.plusSeconds(300)
        );

        LocalDateTime nextRetryAt =
                currentTime.plusSeconds(10);

        int updatedRows = scheduleRetry(
                report.getId(),
                report.getClaimToken(),
                0,
                3,
                nextRetryAt
        );

        assertEquals(1, updatedRows);

        ExecutionReport updatedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.PENDING,
                        updatedReport.getStatus()
                ),
                () -> assertEquals(
                        1,
                        updatedReport.getRetryCount()
                ),
                () -> assertEquals(
                        nextRetryAt,
                        updatedReport.getNextRetryAt()
                ),
                () -> assertNull(
                        updatedReport.getClaimToken()
                ),
                () -> assertNull(
                        updatedReport.getLeaseExpiresAt()
                ),
                () -> assertNull(
                        updatedReport.getGenerationStartedAt()
                ),
                () -> assertEquals(
                        "Temporary report generation failure",
                        updatedReport.getErrorMessage()
                ),
                () -> assertEquals(
                        currentTime,
                        updatedReport.getUpdatedAt()
                ),
                () -> assertEquals(
                        report.getVersion(),
                        updatedReport.getVersion()
                )
        );
    }

    @Test
    void shouldRejectRetryWithIncorrectClaimToken() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime.plusSeconds(300)
        );

        String originalClaimToken = report.getClaimToken();

        int updatedRows = scheduleRetry(
                report.getId(),
                UUID.randomUUID().toString(),
                0,
                3,
                currentTime.plusSeconds(10)
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.GENERATING,
                        unchangedReport.getStatus()
                ),
                () -> assertEquals(
                        originalClaimToken,
                        unchangedReport.getClaimToken()
                ),
                () -> assertEquals(
                        0,
                        unchangedReport.getRetryCount()
                ),
                () -> assertNull(
                        unchangedReport.getNextRetryAt()
                )
        );
    }

    @Test
    void shouldRejectRetryWhenLeaseHasExpired() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime.minusSeconds(1)
        );

        int updatedRows = scheduleRetry(
                report.getId(),
                report.getClaimToken(),
                0,
                3,
                currentTime.plusSeconds(10)
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertEquals(
                ReportStatus.GENERATING,
                unchangedReport.getStatus()
        );

        assertEquals(0, unchangedReport.getRetryCount());
        assertNull(unchangedReport.getNextRetryAt());
    }

    @Test
    void shouldRejectRetryAtExactLeaseExpiration() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime
        );

        int updatedRows = scheduleRetry(
                report.getId(),
                report.getClaimToken(),
                0,
                3,
                currentTime.plusSeconds(10)
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertEquals(
                ReportStatus.GENERATING,
                unchangedReport.getStatus()
        );

        assertEquals(0, unchangedReport.getRetryCount());
    }

    @Test
    void shouldRejectRetryWhenMaximumRetriesReached() {

        ExecutionReport report = createGeneratingReport(
                3,
                currentTime.plusSeconds(300)
        );

        int updatedRows = scheduleRetry(
                report.getId(),
                report.getClaimToken(),
                3,
                3,
                currentTime.plusSeconds(60)
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertEquals(3, unchangedReport.getRetryCount());

        assertEquals(
                ReportStatus.GENERATING,
                unchangedReport.getStatus()
        );

        assertNull(unchangedReport.getNextRetryAt());
    }

    @Test
    void shouldRejectRetryWhenAutomaticRetriesDisabled() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime.plusSeconds(300)
        );

        int updatedRows = scheduleRetry(
                report.getId(),
                report.getClaimToken(),
                0,
                0,
                currentTime.plusSeconds(10)
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertEquals(0, unchangedReport.getRetryCount());
        assertNull(unchangedReport.getNextRetryAt());
    }

    @Test
    void shouldRejectRetryWithStaleRetryCount() {

        ExecutionReport report = createGeneratingReport(
                1,
                currentTime.plusSeconds(300)
        );

        int updatedRows = scheduleRetry(
                report.getId(),
                report.getClaimToken(),
                0,
                3,
                currentTime.plusSeconds(10)
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertEquals(1, unchangedReport.getRetryCount());

        assertEquals(
                ReportStatus.GENERATING,
                unchangedReport.getStatus()
        );

        assertNull(unchangedReport.getNextRetryAt());
    }

    @Test
    void shouldPreventDuplicateRetryScheduling() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime.plusSeconds(300)
        );

        String claimToken = report.getClaimToken();

        LocalDateTime nextRetryAt =
                currentTime.plusSeconds(10);

        int firstResult = scheduleRetry(
                report.getId(),
                claimToken,
                0,
                3,
                nextRetryAt
        );

        int secondResult = scheduleRetry(
                report.getId(),
                claimToken,
                0,
                3,
                nextRetryAt
        );

        assertEquals(1, firstResult);
        assertEquals(0, secondResult);

        ExecutionReport updatedReport =
                getReport(report.getId());

        assertEquals(1, updatedReport.getRetryCount());

        assertEquals(
                ReportStatus.PENDING,
                updatedReport.getStatus()
        );

        assertEquals(
                nextRetryAt,
                updatedReport.getNextRetryAt()
        );
    }

    @Test
    void shouldAllowClaimOnlyAfterScheduledRetryTime() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime.plusSeconds(300)
        );

        LocalDateTime nextRetryAt =
                currentTime.plusSeconds(10);

        int retryResult = scheduleRetry(
                report.getId(),
                report.getClaimToken(),
                0,
                3,
                nextRetryAt
        );

        assertEquals(1, retryResult);

        int earlyClaimResult = claimReport(
                report.getId(),
                UUID.randomUUID().toString()
        );

        assertEquals(0, earlyClaimResult);

        String newClaimToken =
                UUID.randomUUID().toString();

        int eligibleClaimResult =
                executionReportRepository.claimReport(
                        report.getId(),
                        ReportStatus.PENDING,
                        ReportStatus.GENERATING,
                        newClaimToken,
                        nextRetryAt,
                        nextRetryAt.plusSeconds(300)
                );

        assertEquals(1, eligibleClaimResult);

        ExecutionReport updatedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.GENERATING,
                        updatedReport.getStatus()
                ),
                () -> assertEquals(
                        1,
                        updatedReport.getRetryCount()
                ),
                () -> assertEquals(
                        newClaimToken,
                        updatedReport.getClaimToken()
                ),
                () -> assertNull(
                        updatedReport.getNextRetryAt()
                )
        );
    }

    @Test
    void shouldMarkReportGeneratedAndClearRetryTimestamp() {

        ExecutionReport report = createGeneratingReport(
                2,
                currentTime.plusSeconds(300)
        );

        // Intentionally simulate inconsistent legacy data.
        report.setNextRetryAt(currentTime.plusSeconds(10));
        report.setErrorMessage("Previous temporary failure");

        executionReportRepository.saveAndFlush(report);

        int updatedRows = markGenerated(
                report.getId(),
                report.getClaimToken()
        );

        assertEquals(1, updatedRows);

        ExecutionReport updatedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.GENERATED,
                        updatedReport.getStatus()
                ),
                () -> assertEquals(
                        "executions/101/detailed/report-v1/test.pdf",
                        updatedReport.getS3ObjectKey()
                ),
                () -> assertEquals(
                        2048L,
                        updatedReport.getFileSize()
                ),
                () -> assertEquals(
                        currentTime,
                        updatedReport.getGeneratedAt()
                ),
                () -> assertEquals(
                        currentTime,
                        updatedReport.getUpdatedAt()
                ),
                () -> assertEquals(
                        2,
                        updatedReport.getRetryCount()
                ),
                () -> assertNull(
                        updatedReport.getNextRetryAt()
                ),
                () -> assertNull(
                        updatedReport.getClaimToken()
                ),
                () -> assertNull(
                        updatedReport.getLeaseExpiresAt()
                ),
                () -> assertNull(
                        updatedReport.getErrorMessage()
                )
        );
    }

    @Test
    void shouldRejectGeneratedTransitionWithIncorrectClaimToken() {

        ExecutionReport report = createGeneratingReport(
                1,
                currentTime.plusSeconds(300)
        );

        int updatedRows = markGenerated(
                report.getId(),
                UUID.randomUUID().toString()
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.GENERATING,
                        unchangedReport.getStatus()
                ),
                () -> assertEquals(
                        report.getClaimToken(),
                        unchangedReport.getClaimToken()
                ),
                () -> assertNull(
                        unchangedReport.getS3ObjectKey()
                ),
                () -> assertNull(
                        unchangedReport.getGeneratedAt()
                )
        );
    }

    @Test
    void shouldRejectGeneratedTransitionAfterLeaseExpiration() {

        ExecutionReport report = createGeneratingReport(
                1,
                currentTime.minusSeconds(1)
        );

        int updatedRows = markGenerated(
                report.getId(),
                report.getClaimToken()
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertEquals(
                ReportStatus.GENERATING,
                unchangedReport.getStatus()
        );

        assertNull(unchangedReport.getS3ObjectKey());
        assertNull(unchangedReport.getGeneratedAt());
    }

    @Test
    void shouldMarkReportFailedAndClearRetryTimestamp() {

        ExecutionReport report = createGeneratingReport(
                3,
                currentTime.plusSeconds(300)
        );

        // Intentionally simulate inconsistent legacy data.
        report.setNextRetryAt(currentTime.plusSeconds(10));
        report.setS3ObjectKey("old-object.pdf");
        report.setFileSize(1024L);
        report.setGeneratedAt(currentTime.minusSeconds(30));

        executionReportRepository.saveAndFlush(report);

        int updatedRows = markFailed(
                report.getId(),
                report.getClaimToken()
        );

        assertEquals(1, updatedRows);

        ExecutionReport updatedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.FAILED,
                        updatedReport.getStatus()
                ),
                () -> assertEquals(
                        "Report generation failed",
                        updatedReport.getErrorMessage()
                ),
                () -> assertEquals(
                        3,
                        updatedReport.getRetryCount()
                ),
                () -> assertEquals(
                        currentTime,
                        updatedReport.getUpdatedAt()
                ),
                () -> assertNull(
                        updatedReport.getNextRetryAt()
                ),
                () -> assertNull(
                        updatedReport.getClaimToken()
                ),
                () -> assertNull(
                        updatedReport.getLeaseExpiresAt()
                ),
                () -> assertNull(
                        updatedReport.getS3ObjectKey()
                ),
                () -> assertNull(
                        updatedReport.getFileSize()
                ),
                () -> assertNull(
                        updatedReport.getGeneratedAt()
                )
        );
    }

    @Test
    void shouldRejectFailedTransitionWithIncorrectClaimToken() {

        ExecutionReport report = createGeneratingReport(
                1,
                currentTime.plusSeconds(300)
        );

        int updatedRows = markFailed(
                report.getId(),
                UUID.randomUUID().toString()
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertEquals(
                ReportStatus.GENERATING,
                unchangedReport.getStatus()
        );

        assertEquals(
                report.getClaimToken(),
                unchangedReport.getClaimToken()
        );

        assertNull(unchangedReport.getErrorMessage());
    }

    @Test
    void shouldRejectFailedTransitionAfterLeaseExpiration() {

        ExecutionReport report = createGeneratingReport(
                1,
                currentTime.minusSeconds(1)
        );

        int updatedRows = markFailed(
                report.getId(),
                report.getClaimToken()
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertEquals(
                ReportStatus.GENERATING,
                unchangedReport.getStatus()
        );

        assertNull(unchangedReport.getErrorMessage());
    }

    @Test
    void shouldRecoverExpiredReportWithRetryDelay() {

        ExecutionReport report = createGeneratingReport(
                1,
                currentTime.minusSeconds(10)
        );

        LocalDateTime nextRetryAt =
                currentTime.plusSeconds(20);

        int updatedRows = recoverExpired(
                report.getId(),
                1,
                3,
                nextRetryAt
        );

        assertEquals(1, updatedRows);

        ExecutionReport updatedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.PENDING,
                        updatedReport.getStatus()
                ),
                () -> assertEquals(
                        2,
                        updatedReport.getRetryCount()
                ),
                () -> assertEquals(
                        nextRetryAt,
                        updatedReport.getNextRetryAt()
                ),
                () -> assertNull(
                        updatedReport.getClaimToken()
                ),
                () -> assertNull(
                        updatedReport.getLeaseExpiresAt()
                ),
                () -> assertNull(
                        updatedReport.getGenerationStartedAt()
                ),
                () -> assertEquals(
                        "Report generation lease expired",
                        updatedReport.getErrorMessage()
                ),
                () -> assertEquals(
                        currentTime,
                        updatedReport.getUpdatedAt()
                )
        );
    }

    @Test
    void shouldRecoverReportAtExactLeaseExpiration() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime
        );

        LocalDateTime nextRetryAt =
                currentTime.plusSeconds(10);

        int updatedRows = recoverExpired(
                report.getId(),
                0,
                3,
                nextRetryAt
        );

        assertEquals(1, updatedRows);

        ExecutionReport updatedReport =
                getReport(report.getId());

        assertEquals(
                ReportStatus.PENDING,
                updatedReport.getStatus()
        );

        assertEquals(1, updatedReport.getRetryCount());

        assertEquals(
                nextRetryAt,
                updatedReport.getNextRetryAt()
        );
    }

    @Test
    void shouldRejectRecoveryWhenLeaseIsStillValid() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime.plusSeconds(60)
        );

        int updatedRows = recoverExpired(
                report.getId(),
                0,
                3,
                currentTime.plusSeconds(10)
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.GENERATING,
                        unchangedReport.getStatus()
                ),
                () -> assertEquals(
                        0,
                        unchangedReport.getRetryCount()
                ),
                () -> assertEquals(
                        report.getClaimToken(),
                        unchangedReport.getClaimToken()
                ),
                () -> assertNull(
                        unchangedReport.getNextRetryAt()
                )
        );
    }

    @Test
    void shouldRejectRecoveryWithStaleRetryCount() {

        ExecutionReport report = createGeneratingReport(
                2,
                currentTime.minusSeconds(10)
        );

        int updatedRows = recoverExpired(
                report.getId(),
                1,
                3,
                currentTime.plusSeconds(20)
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertEquals(2, unchangedReport.getRetryCount());

        assertEquals(
                ReportStatus.GENERATING,
                unchangedReport.getStatus()
        );

        assertNull(unchangedReport.getNextRetryAt());
    }

    @Test
    void shouldRejectRecoveryWhenMaximumRetriesReached() {

        ExecutionReport report = createGeneratingReport(
                3,
                currentTime.minusSeconds(10)
        );

        int updatedRows = recoverExpired(
                report.getId(),
                3,
                3,
                currentTime.plusSeconds(60)
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertEquals(3, unchangedReport.getRetryCount());

        assertEquals(
                ReportStatus.GENERATING,
                unchangedReport.getStatus()
        );
    }

    @Test
    void shouldFailExpiredReportWhenRetryBudgetExhausted() {

        ExecutionReport report = createGeneratingReport(
                3,
                currentTime.minusSeconds(10)
        );

        // Verify defensive cleanup.
        report.setNextRetryAt(currentTime.plusSeconds(10));

        executionReportRepository.saveAndFlush(report);

        int updatedRows = failExpired(
                report.getId(),
                3
        );

        assertEquals(1, updatedRows);

        ExecutionReport updatedReport =
                getReport(report.getId());

        assertAll(
                () -> assertEquals(
                        ReportStatus.FAILED,
                        updatedReport.getStatus()
                ),
                () -> assertEquals(
                        3,
                        updatedReport.getRetryCount()
                ),
                () -> assertNull(
                        updatedReport.getNextRetryAt()
                ),
                () -> assertNull(
                        updatedReport.getClaimToken()
                ),
                () -> assertNull(
                        updatedReport.getLeaseExpiresAt()
                ),
                () -> assertEquals(
                        "Report generation lease expired and maximum retries reached",
                        updatedReport.getErrorMessage()
                ),
                () -> assertEquals(
                        currentTime,
                        updatedReport.getUpdatedAt()
                )
        );
    }

    @Test
    void shouldRejectExpiredFailureWhenRetryBudgetRemains() {

        ExecutionReport report = createGeneratingReport(
                2,
                currentTime.minusSeconds(10)
        );

        int updatedRows = failExpired(
                report.getId(),
                3
        );

        assertEquals(0, updatedRows);

        ExecutionReport unchangedReport =
                getReport(report.getId());

        assertEquals(
                ReportStatus.GENERATING,
                unchangedReport.getStatus()
        );

        assertEquals(2, unchangedReport.getRetryCount());
        assertNull(unchangedReport.getErrorMessage());
    }

    @Test
    void shouldPreventDuplicateExpiredLeaseRecovery() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime.minusSeconds(10)
        );

        LocalDateTime nextRetryAt =
                currentTime.plusSeconds(10);

        int firstResult = recoverExpired(
                report.getId(),
                0,
                3,
                nextRetryAt
        );

        int secondResult = recoverExpired(
                report.getId(),
                0,
                3,
                nextRetryAt
        );

        assertEquals(1, firstResult);
        assertEquals(0, secondResult);

        ExecutionReport updatedReport =
                getReport(report.getId());

        assertEquals(
                ReportStatus.PENDING,
                updatedReport.getStatus()
        );

        assertEquals(1, updatedReport.getRetryCount());

        assertEquals(
                nextRetryAt,
                updatedReport.getNextRetryAt()
        );
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void shouldAllowOnlyOneConcurrentWorkerToClaimReport()
            throws Exception {

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        Long reportId = transactionTemplate.execute(status -> {

            ExecutionReport report = createReport(
                    999L,
                    ReportStatus.PENDING,
                    null
            );

            return report.getId();
        });

        assertNotNull(reportId);

        ExecutorService executorService =
                Executors.newFixedThreadPool(2);

        CountDownLatch readyLatch =
                new CountDownLatch(2);

        CountDownLatch startLatch =
                new CountDownLatch(1);

        String firstClaimToken =
                UUID.randomUUID().toString();

        String secondClaimToken =
                UUID.randomUUID().toString();

        try {

            Callable<Integer> firstWorker = () -> {

                readyLatch.countDown();

                if (!startLatch.await(5, TimeUnit.SECONDS)) {

                    throw new IllegalStateException(
                            "First worker start timed out"
                    );
                }

                return transactionTemplate.execute(status ->
                        claimReport(
                                reportId,
                                firstClaimToken
                        )
                );
            };

            Callable<Integer> secondWorker = () -> {

                readyLatch.countDown();

                if (!startLatch.await(5, TimeUnit.SECONDS)) {

                    throw new IllegalStateException(
                            "Second worker start timed out"
                    );
                }

                return transactionTemplate.execute(status ->
                        claimReport(
                                reportId,
                                secondClaimToken
                        )
                );
            };

            Future<Integer> firstFuture =
                    executorService.submit(firstWorker);

            Future<Integer> secondFuture =
                    executorService.submit(secondWorker);

            assertTrue(
                    readyLatch.await(5, TimeUnit.SECONDS),
                    "Both workers should be ready"
            );

            startLatch.countDown();

            int firstResult =
                    firstFuture.get(10, TimeUnit.SECONDS);

            int secondResult =
                    secondFuture.get(10, TimeUnit.SECONDS);

            assertTrue(
                    (firstResult == 1 && secondResult == 0)
                            ||
                            (firstResult == 0 && secondResult == 1),
                    "Exactly one worker must claim the report"
            );

            String winningClaimToken =
                    firstResult == 1
                            ? firstClaimToken
                            : secondClaimToken;

            ExecutionReport updatedReport =
                    transactionTemplate.execute(status ->
                            getReport(reportId)
                    );

            assertNotNull(updatedReport);

            assertAll(
                    () -> assertEquals(
                            ReportStatus.GENERATING,
                            updatedReport.getStatus()
                    ),
                    () -> assertEquals(
                            winningClaimToken,
                            updatedReport.getClaimToken()
                    ),
                    () -> assertEquals(
                            0,
                            updatedReport.getRetryCount()
                    ),
                    () -> assertEquals(
                            currentTime.plusSeconds(300),
                            updatedReport.getLeaseExpiresAt()
                    ),
                    () -> assertNull(
                            updatedReport.getNextRetryAt()
                    )
            );

        } finally {

            startLatch.countDown();

            executorService.shutdownNow();

            boolean terminated =
                    executorService.awaitTermination(
                            15,
                            TimeUnit.SECONDS
                    );

            if (terminated) {

                transactionTemplate.executeWithoutResult(
                        status ->
                                executionReportRepository
                                        .deleteById(reportId)
                );

            } else {

                throw new IllegalStateException(
                        "Workers did not terminate. "
                                + "Manual test record cleanup may be required. "
                                + "Report ID: " + reportId
                );
            }
        }
    }

    private int renewLease(
            Long reportId,
            String claimToken,
            LocalDateTime newLeaseExpiresAt
    ) {

        return executionReportRepository.renewLease(
                reportId,
                ReportStatus.GENERATING,
                claimToken,
                currentTime,
                newLeaseExpiresAt
        );
    }

    @Test
    void shouldRenewValidReportLease() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime.plusSeconds(100)
        );

        LocalDateTime newLeaseExpiresAt =
                currentTime.plusSeconds(300);

        int updatedRows = renewLease(
                report.getId(),
                report.getClaimToken(),
                newLeaseExpiresAt
        );

        assertEquals(1, updatedRows);

        ExecutionReport updatedReport =
                getReport(report.getId());

        assertEquals(
                newLeaseExpiresAt,
                updatedReport.getLeaseExpiresAt()
        );

        assertEquals(
                ReportStatus.GENERATING,
                updatedReport.getStatus()
        );

        assertEquals(
                report.getClaimToken(),
                updatedReport.getClaimToken()
        );

        assertEquals(0, updatedReport.getRetryCount());
    }


    @Test
    void shouldRejectLeaseRenewalWithIncorrectClaimToken() {

        LocalDateTime originalLease =
                currentTime.plusSeconds(100);

        ExecutionReport report = createGeneratingReport(
                0, originalLease
        );

        int updatedRows = renewLease(
                report.getId(),
                UUID.randomUUID().toString(),
                currentTime.plusSeconds(300)
        );

        assertEquals(0, updatedRows);

        assertEquals(
                originalLease,
                getReport(report.getId()).getLeaseExpiresAt()
        );
    }


    @Test
    void shouldRejectRenewalForExpiredLease() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime.minusSeconds(10)
        );

        int updatedRows = renewLease(
                report.getId(),
                report.getClaimToken(),
                currentTime.plusSeconds(300)
        );

        assertEquals(0, updatedRows);
    }


    @Test
    void shouldRejectRenewalAtExactLeaseExpiryTime() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime
        );

        int updatedRows = renewLease(
                report.getId(),
                report.getClaimToken(),
                currentTime.plusSeconds(300)
        );

        assertEquals(0, updatedRows);
    }


    @Test
    void shouldNotShortenExistingLease() {

        LocalDateTime originalLease =
                currentTime.plusSeconds(500);

        ExecutionReport report = createGeneratingReport(
                0,
                originalLease
        );

        int updatedRows = renewLease(
                report.getId(),
                report.getClaimToken(),
                currentTime.plusSeconds(300)
        );

        assertEquals(0, updatedRows);

        assertEquals(
                originalLease,
                getReport(report.getId()).getLeaseExpiresAt()
        );
    }


    @Test
    void shouldRejectRenewalWhenNewLeaseEqualsExistingLease() {

        LocalDateTime originalLease =
                currentTime.plusSeconds(300);

        ExecutionReport report = createGeneratingReport(
                0,
                originalLease
        );

        int updatedRows = renewLease(
                report.getId(),
                report.getClaimToken(),
                originalLease
        );

        assertEquals(0, updatedRows);
    }


    @Test
    void shouldRejectLeaseRenewalAfterReportGenerated() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime.plusSeconds(300)
        );

        Long reportId = report.getId();

        String claimToken = report.getClaimToken();

        assertEquals(
                1,
                markGenerated(reportId, claimToken)
        );

        int updatedRows = renewLease(
                reportId,
                claimToken,
                currentTime.plusSeconds(600)
        );

        assertEquals(0, updatedRows);

        assertEquals(
                ReportStatus.GENERATED,
                getReport(reportId).getStatus()
        );

        assertNull(getReport(reportId).getLeaseExpiresAt());
    }


    @Test
    void shouldRejectLeaseRenewalAfterReportRequeued() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime.minusSeconds(10)
        );

        Long reportId = report.getId();

        String claimToken = report.getClaimToken();

        assertEquals(
                1,
                recoverExpired(
                        reportId,
                        0,
                        3,
                        currentTime.plusSeconds(10)
                )
        );

        int updatedRows = renewLease(
                reportId,
                claimToken,
                currentTime.plusSeconds(300)
        );

        assertEquals(0, updatedRows);

        assertEquals(
                ReportStatus.PENDING,
                getReport(reportId).getStatus()
        );
    }


    @Test
    void shouldPreventRecoveryAfterSuccessfulLeaseRenewal() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime.plusSeconds(10)
        );

        Long reportId = report.getId();

        String claimToken = report.getClaimToken();

        assertEquals(
                1,
                renewLease(
                        reportId,
                        claimToken,
                        currentTime.plusSeconds(300)
                )
        );

        LocalDateTime recoveryTime =
                currentTime.plusSeconds(20);

        int recoveredRows =
                executionReportRepository.recoverExpiredReport(
                        reportId,
                        ReportStatus.GENERATING,
                        ReportStatus.PENDING,
                        recoveryTime,
                        3,
                        0,
                        recoveryTime.plusSeconds(10),
                        "Report generation lease expired"
                );

        assertEquals(0, recoveredRows);

        assertEquals(
                ReportStatus.GENERATING,
                getReport(reportId).getStatus()
        );
    }

    @Test
    void shouldFindReportWithExpiredLease() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime.minusSeconds(10)
        );

        List<Long> expiredIds =
                executionReportRepository.findExpiredReportIds(
                        ReportStatus.GENERATING,
                        currentTime,
                        PageRequest.of(0, 10)
                );

        assertTrue(expiredIds.contains(report.getId()));
    }


    @Test
    void shouldFindReportAtExactLeaseExpiryTime() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime
        );

        List<Long> expiredIds =
                executionReportRepository.findExpiredReportIds(
                        ReportStatus.GENERATING,
                        currentTime,
                        PageRequest.of(0, 10)
                );

        assertTrue(expiredIds.contains(report.getId()));
    }


    @Test
    void shouldExcludeReportWithValidLease() {

        ExecutionReport report = createGeneratingReport(
                0,
                currentTime.plusSeconds(300)
        );

        List<Long> expiredIds =
                executionReportRepository.findExpiredReportIds(
                        ReportStatus.GENERATING,
                        currentTime,
                        PageRequest.of(0, 10)
                );

        assertFalse(expiredIds.contains(report.getId()));
    }


    @Test
    void shouldExcludeReportWithNullLease() {

        ExecutionReport report = createGeneratingReport(
                0,
                null
        );

        List<Long> expiredIds =
                executionReportRepository.findExpiredReportIds(
                        ReportStatus.GENERATING,
                        currentTime,
                        PageRequest.of(0, 10)
                );

        assertFalse(expiredIds.contains(report.getId()));
    }


    @Test
    void shouldExcludePendingReportsFromExpiredLeaseDiscovery() {

        ExecutionReport report = createReport(
                101L,
                ReportStatus.PENDING,
                null
        );

        report.setLeaseExpiresAt(
                currentTime.minusSeconds(10)
        );

        executionReportRepository.saveAndFlush(report);

        List<Long> expiredIds =
                executionReportRepository.findExpiredReportIds(
                        ReportStatus.GENERATING,
                        currentTime,
                        PageRequest.of(0, 10)
                );

        assertFalse(expiredIds.contains(report.getId()));
    }


}