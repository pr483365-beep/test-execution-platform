package com.ramya.shop.executionservice.dto;

import com.ramya.shop.executionservice.enums.ExecutionStatus;
import lombok.Getter;
import lombok.Setter;
import lombok.Builder;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
public class TestExecutionResponse {

    private Long id;

    private Long projectId;

    private Long testSuiteId;

    private String executionName;

    private String environment;

    private ExecutionStatus status;

    private Long startedBy;

    private LocalDateTime startedAt;

    private LocalDateTime completedAt;

    private Integer totalTestCases;

    private Integer passedCount;

    private Integer failedCount;

    private Integer blockedCount;

    private String abortReason;

    private Long abortedBy;

    private Long executionRevision;
}