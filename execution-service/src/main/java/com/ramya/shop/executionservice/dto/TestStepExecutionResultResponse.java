package com.ramya.shop.executionservice.dto;

import com.ramya.shop.executionservice.enums.TestCaseExecutionStatus;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class TestStepExecutionResultResponse {

    private Long id;

    private Long executionResultId;

    private Long originalStepId;

    private Integer stepNumber;

    private String action;

    private String input;

    private String expectedResult;

    private String actualResult;

    private TestCaseExecutionStatus status;
}