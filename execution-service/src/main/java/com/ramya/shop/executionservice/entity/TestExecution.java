package com.ramya.shop.executionservice.entity;

import com.ramya.shop.executionservice.enums.ExecutionStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "test_executions")
public class TestExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long projectId;

    private Long testSuiteId;

    @Column(nullable = false, length = 150)
    private String executionName;

    @Column(nullable = false, length = 100)
    private String environment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ExecutionStatus status = ExecutionStatus.IN_PROGRESS;

    @Column(nullable = false)
    private Long startedBy;

    @Column(nullable = false, updatable = false)
    private LocalDateTime startedAt;

    private LocalDateTime completedAt;

    @Column(nullable = false)
    private Integer totalTestCases = 0;

    @Column(nullable = false)
    private Integer passedCount = 0;

    @Column(nullable = false)
    private Integer failedCount = 0;

    @Column(nullable = false)
    private Integer blockedCount = 0;

    @Column(length = 500)
    private String abortReason;

    private Long abortedBy;

    @Column(name = "execution_revision", nullable = false)
    private Long executionRevision = 1L;

    @PrePersist
    public void onCreate() {
        this.startedAt = LocalDateTime.now();
    }
}