package com.ramya.shop.reportingservice.dto.execution;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class TestExecutionResultDetailsResponse {

    private TestExecutionResultResponse testCaseResult;

    private List<TestStepExecutionResultResponse> steps;
}