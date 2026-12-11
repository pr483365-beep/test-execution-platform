package com.ramya.shop.reportingservice.repository;

import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.enums.ReportType;
import com.ramya.shop.reportingservice.enums.ReportStatus;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ExecutionReportRepository
        extends JpaRepository<ExecutionReport, Long> {

    Optional<ExecutionReport>
    findByExecutionIdAndReportTypeAndExecutionRevision(
            Long executionId,
            ReportType reportType,
            Long executionRevision
    );

    Optional<ExecutionReport> findBySourceEventId(
            String sourceEventId
    );

    List<ExecutionReport>
    findAllByExecutionIdOrderByRequestedAtDesc(
            Long executionId
    );

    List<ExecutionReport>
    findAllByExecutionIdAndReportTypeOrderByVersionDesc(
            Long executionId,
            ReportType reportType
    );

    @Query("""
        SELECT COALESCE(MAX(r.version), 0)
        FROM ExecutionReport r
        WHERE r.executionId = :executionId
        AND r.reportType = :reportType
        """)
    Integer findLatestVersion(
            @Param("executionId") Long executionId,
            @Param("reportType") ReportType reportType
    );

    List<ExecutionReport> findAllByStatus(
            ReportStatus status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT r FROM ExecutionReport r
        WHERE r.executionId = :executionId
        AND r.reportType = :reportType
        AND r.executionRevision = :executionRevision
        """)
    Optional<ExecutionReport> findReportForUpdate(
            @Param("executionId") Long executionId,
            @Param("reportType") ReportType reportType,
            @Param("executionRevision") Long executionRevision
    );

    @Modifying(
            clearAutomatically = true,
            flushAutomatically = true
    )
    @Query("""
        UPDATE ExecutionReport r
        SET r.status = :generatingStatus,
            r.claimToken = :claimToken,
            r.generationStartedAt = :startedAt,
            r.leaseExpiresAt = :leaseExpiresAt,
            r.updatedAt = :startedAt,
            r.nextRetryAt = NULL
        WHERE r.id = :reportId
        AND r.status = :pendingStatus
        AND (
            r.nextRetryAt IS NULL
            OR r.nextRetryAt <= :startedAt
        )
        """)
    int claimReport(
            @Param("reportId") Long reportId,
            @Param("pendingStatus") ReportStatus pendingStatus,
            @Param("generatingStatus") ReportStatus generatingStatus,
            @Param("claimToken") String claimToken,
            @Param("startedAt") LocalDateTime startedAt,
            @Param("leaseExpiresAt") LocalDateTime leaseExpiresAt
    );

    Optional<ExecutionReport> findByIdAndStatusAndClaimToken(
            Long id,
            ReportStatus status,
            String claimToken
    );

    @Modifying(
            clearAutomatically = true,
            flushAutomatically = true
    )
    @Query("""
        UPDATE ExecutionReport r
        SET r.status = :generatedStatus,
            r.s3ObjectKey = :objectKey,
            r.fileSize = :fileSize,
            r.generatedAt = :generatedAt,
            r.updatedAt = :generatedAt,
            r.errorMessage = NULL,
            r.claimToken = NULL,
            r.leaseExpiresAt = NULL,
            r.nextRetryAt = NULL
        WHERE r.id = :reportId
        AND r.status = :generatingStatus
        AND r.claimToken = :claimToken
        AND r.leaseExpiresAt > :generatedAt
        """)
    int markReportGenerated(
            @Param("reportId") Long reportId,
            @Param("generatingStatus") ReportStatus generatingStatus,
            @Param("generatedStatus") ReportStatus generatedStatus,
            @Param("claimToken") String claimToken,
            @Param("objectKey") String objectKey,
            @Param("fileSize") Long fileSize,
            @Param("generatedAt") LocalDateTime generatedAt
    );

    @Modifying(
            clearAutomatically = true,
            flushAutomatically = true
    )
    @Query("""
        UPDATE ExecutionReport r
        SET r.status = :failedStatus,
            r.errorMessage = :errorMessage,
            r.updatedAt = :failedAt,
            r.claimToken = NULL,
            r.leaseExpiresAt = NULL,
            r.s3ObjectKey = NULL,
            r.fileSize = NULL,
            r.generatedAt = NULL,
            r.nextRetryAt = NULL
        WHERE r.id = :reportId
        AND r.status = :generatingStatus
        AND r.claimToken = :claimToken
        AND r.leaseExpiresAt > :failedAt
        """)
    int markReportFailed(
            @Param("reportId") Long reportId,
            @Param("generatingStatus") ReportStatus generatingStatus,
            @Param("failedStatus") ReportStatus failedStatus,
            @Param("claimToken") String claimToken,
            @Param("errorMessage") String errorMessage,
            @Param("failedAt") LocalDateTime failedAt
    );

    @Modifying(
            clearAutomatically = true,
            flushAutomatically = true
    )
    @Query("""
        UPDATE ExecutionReport r
        SET r.leaseExpiresAt = :newLeaseExpiresAt,
            r.updatedAt = :currentTime
        WHERE r.id = :reportId
        AND r.status = :generatingStatus
        AND r.claimToken = :claimToken
        AND r.leaseExpiresAt > :currentTime
        AND r.leaseExpiresAt < :newLeaseExpiresAt
        """)
    int renewLease(
            @Param("reportId") Long reportId,
            @Param("generatingStatus") ReportStatus generatingStatus,
            @Param("claimToken") String claimToken,
            @Param("currentTime") LocalDateTime currentTime,
            @Param("newLeaseExpiresAt") LocalDateTime newLeaseExpiresAt
    );

    @Query("""
        SELECT r.id
        FROM ExecutionReport r
        WHERE r.status = :generatingStatus
        AND r.leaseExpiresAt <= :currentTime
        ORDER BY r.leaseExpiresAt ASC, r.id ASC
        """)
    List<Long> findExpiredReportIds(
            @Param("generatingStatus") ReportStatus generatingStatus,
            @Param("currentTime") LocalDateTime currentTime,
            Pageable pageable
    );

    @Modifying(
            clearAutomatically = true,
            flushAutomatically = true
    )
    @Query("""
        UPDATE ExecutionReport r
        SET r.status = :pendingStatus,
            r.claimToken = NULL,
            r.leaseExpiresAt = NULL,
            r.generationStartedAt = NULL,
            r.errorMessage = :errorMessage,
            r.retryCount = r.retryCount + 1,
            r.nextRetryAt = :nextRetryAt,
            r.updatedAt = :currentTime
        WHERE r.id = :reportId
        AND r.status = :generatingStatus
        AND r.leaseExpiresAt <= :currentTime
        AND r.retryCount = :expectedRetryCount
        AND r.retryCount < :maxRetries
        """)
    int recoverExpiredReport(
            @Param("reportId") Long reportId,
            @Param("generatingStatus") ReportStatus generatingStatus,
            @Param("pendingStatus") ReportStatus pendingStatus,
            @Param("currentTime") LocalDateTime currentTime,
            @Param("maxRetries") int maxRetries,
            @Param("expectedRetryCount") int expectedRetryCount,
            @Param("nextRetryAt") LocalDateTime nextRetryAt,
            @Param("errorMessage") String errorMessage
    );

    @Modifying(
            clearAutomatically = true,
            flushAutomatically = true
    )
    @Query("""
        UPDATE ExecutionReport r
        SET r.status = :failedStatus,
            r.errorMessage = :errorMessage,
            r.claimToken = NULL,
            r.leaseExpiresAt = NULL,
            r.nextRetryAt = NULL,
            r.updatedAt = :currentTime
        WHERE r.id = :reportId
        AND r.status = :generatingStatus
        AND r.leaseExpiresAt <= :currentTime
        AND r.retryCount >= :maxRetries
        """)
    int failExpiredReport(
            @Param("reportId") Long reportId,
            @Param("generatingStatus") ReportStatus generatingStatus,
            @Param("failedStatus") ReportStatus failedStatus,
            @Param("errorMessage") String errorMessage,
            @Param("currentTime") LocalDateTime currentTime,
            @Param("maxRetries") int maxRetries
    );

    @Query("""
        SELECT r.id
        FROM ExecutionReport r
        WHERE r.status = :status
        AND (
            r.nextRetryAt IS NULL
            OR r.nextRetryAt <= :currentTime
        )
        ORDER BY r.requestedAt ASC, r.id ASC
        """)
    List<Long> findPendingReportIds(
            @Param("status") ReportStatus status,
            @Param("currentTime") LocalDateTime currentTime,
            Pageable pageable
    );

    @Modifying(
            clearAutomatically = true,
            flushAutomatically = true
    )
    @Query("""
        UPDATE ExecutionReport r
        SET r.status = :pendingStatus,
            r.retryCount = r.retryCount + 1,
            r.nextRetryAt = :nextRetryAt,
            r.claimToken = NULL,
            r.leaseExpiresAt = NULL,
            r.generationStartedAt = NULL,
            r.errorMessage = :errorMessage,
            r.updatedAt = :currentTime
        WHERE r.id = :reportId
        AND r.status = :generatingStatus
        AND r.claimToken = :claimToken
        AND r.leaseExpiresAt > :currentTime
        AND r.retryCount = :expectedRetryCount
        AND r.retryCount < :maxRetries
        """)
    int scheduleReportRetry(
            @Param("reportId") Long reportId,
            @Param("generatingStatus") ReportStatus generatingStatus,
            @Param("pendingStatus") ReportStatus pendingStatus,
            @Param("claimToken") String claimToken,
            @Param("expectedRetryCount") int expectedRetryCount,
            @Param("maxRetries") int maxRetries,
            @Param("nextRetryAt") LocalDateTime nextRetryAt,
            @Param("errorMessage") String errorMessage,
            @Param("currentTime") LocalDateTime currentTime
    );


}