package com.ramya.shop.reportingservice.dto.execution;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class TestExecutionResultResponse {

    private Long id;

    private Long executionId;

    private Long testCaseId;

    private String testCaseTitle;

    private String description;

    private String preconditions;

    private String status;

    private String actualResult;

    private String comments;

    private Long executedBy;

    private LocalDateTime executedAt;
}