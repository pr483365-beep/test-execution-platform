package com.ramya.shop.reportingservice.dto.execution;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class TestExecutionResponse {

    private Long id;

    private Long projectId;

    private Long testSuiteId;

    private String executionName;

    private String environment;

    private String status;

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