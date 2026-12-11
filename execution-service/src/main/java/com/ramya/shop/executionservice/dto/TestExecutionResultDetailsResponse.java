package com.ramya.shop.executionservice.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class TestExecutionResultDetailsResponse {

    private TestExecutionResultResponse testCaseResult;

    private List<TestStepExecutionResultResponse> steps;
}