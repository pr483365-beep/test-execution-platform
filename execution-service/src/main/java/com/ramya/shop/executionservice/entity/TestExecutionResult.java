package com.ramya.shop.executionservice.entity;

import com.ramya.shop.executionservice.enums.TestCaseExecutionStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "test_execution_results")
public class TestExecutionResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "execution_id", nullable = false)
    private TestExecution execution;

    @Column(nullable = false)
    private Long testCaseId;

    @Column(nullable = false, length = 150)
    private String testCaseTitle;

    @Column(length = 500)
    private String description;

    @Column(length = 500)
    private String preconditions;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TestCaseExecutionStatus status = TestCaseExecutionStatus.NOT_RUN;

    @Column(columnDefinition = "TEXT")
    private String actualResult;

    @Column(columnDefinition = "TEXT")
    private String comments;

    private Long executedBy;

    private LocalDateTime executedAt;
}