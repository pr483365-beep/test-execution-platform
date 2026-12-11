package com.ramya.shop.reportingservice.dto.execution;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TestStepExecutionResultResponse {

    private Long id;

    private Long executionResultId;

    private Long originalStepId;

    private Integer stepNumber;

    private String action;

    private String input;

    private String expectedResult;

    private String actualResult;

    private String status;
}