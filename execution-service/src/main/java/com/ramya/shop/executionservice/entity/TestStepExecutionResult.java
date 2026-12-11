package com.ramya.shop.executionservice.entity;

import com.ramya.shop.executionservice.enums.TestCaseExecutionStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "test_step_execution_results")
public class TestStepExecutionResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "execution_result_id", nullable = false)
    private TestExecutionResult executionResult;

    private Long originalStepId;

    @Column(nullable = false)
    private Integer stepNumber;

    @Column(nullable = false, length = 500)
    private String action;

    @Column(columnDefinition = "TEXT")
    private String input;

    @Column(nullable = false, length = 500)
    private String expectedResult;

    @Column(columnDefinition = "TEXT")
    private String actualResult;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TestCaseExecutionStatus status =
            TestCaseExecutionStatus.NOT_RUN;
}
