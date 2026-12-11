package com.ramya.shop.executionservice.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class TestExecutionDetailsResponse {

    private TestExecutionResponse execution;

    private List<TestExecutionResultDetailsResponse> testCaseResults;
}