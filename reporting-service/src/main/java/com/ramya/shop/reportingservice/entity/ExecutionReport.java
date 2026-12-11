package com.ramya.shop.reportingservice.entity;

import com.ramya.shop.reportingservice.enums.ReportType;
import com.ramya.shop.reportingservice.enums.ReportGenerationType;
import com.ramya.shop.reportingservice.enums.ReportStatus;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "execution_reports",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_execution_report_revision",
                        columnNames = {
                                "execution_id",
                                "report_type",
                                "execution_revision"
                        }
                ),
                @UniqueConstraint(
                        name = "uk_execution_report_version",
                        columnNames = {
                                "execution_id",
                                "report_type",
                                "version"
                        }
                ),
                @UniqueConstraint(
                        name = "uk_report_source_event",
                        columnNames = "source_event_id"
                )
        },
        indexes = {
                @Index(
                        name = "idx_report_status",
                        columnList = "status"
                ),
                @Index(
                        name = "idx_report_status_lease",
                        columnList = "status, lease_expires_at"
                )
        }
)
public class ExecutionReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "execution_id", nullable = false)
    private Long executionId;

    @Column(name = "execution_revision", nullable = false)
    private Long executionRevision;

    @Column(nullable = false, length = 255)
    private String reportName;

    @Enumerated(EnumType.STRING)
    @Column(name = "report_type", nullable = false, length = 20)
    private ReportType reportType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReportGenerationType generationType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReportStatus status = ReportStatus.PENDING;

    @Column(nullable = false)
    private Integer version;

    @Column(length = 1024)
    private String s3ObjectKey;

    private Long fileSize;

    @Column(nullable = false)
    private Long requestedBy;

    @Column(name = "source_event_id", length = 36)
    private String sourceEventId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime requestedAt;

    private LocalDateTime generatedAt;

    @Column(length = 2000)
    private String errorMessage;

    @Column(nullable = false)
    private Integer retryCount = 0;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "claim_token", length = 36)
    private String claimToken;

    @Column(name = "generation_started_at")
    private LocalDateTime generationStartedAt;

    @Column(name = "lease_expires_at")
    private LocalDateTime leaseExpiresAt;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    @PrePersist
    public void prePersist() {

        LocalDateTime now =
                LocalDateTime.now(ZoneOffset.UTC);

        requestedAt = now;
        updatedAt = now;
    }

    @PreUpdate
    public void preUpdate() {

        updatedAt = LocalDateTime.now(ZoneOffset.UTC);
    }
}