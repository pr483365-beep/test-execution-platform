package com.ramya.shop.executionservice.dto;

import com.ramya.shop.executionservice.enums.TestCaseExecutionStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class TestExecutionResultResponse {

    private Long id;

    private Long executionId;

    private Long testCaseId;

    private String testCaseTitle;

    private String description;

    private String preconditions;

    private TestCaseExecutionStatus status;

    private String actualResult;

    private String comments;

    private Long executedBy;

    private LocalDateTime executedAt;
}