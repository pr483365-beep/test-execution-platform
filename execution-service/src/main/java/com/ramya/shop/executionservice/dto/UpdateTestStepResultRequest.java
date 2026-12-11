package com.ramya.shop.executionservice.dto;

import com.ramya.shop.executionservice.enums.TestCaseExecutionStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateTestStepResultRequest {

    @NotNull(message = "Test step status is required")
    private TestCaseExecutionStatus status;

    private String actualResult;
}