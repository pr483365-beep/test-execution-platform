package com.ramya.shop.reportingservice.dto.execution;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class TestExecutionDetailsResponse {

    private TestExecutionResponse execution;

    private List<TestExecutionResultDetailsResponse> testCaseResults;
}