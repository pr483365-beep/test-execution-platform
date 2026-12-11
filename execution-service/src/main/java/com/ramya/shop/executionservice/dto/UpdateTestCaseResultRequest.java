package com.ramya.shop.executionservice.dto;

import com.ramya.shop.executionservice.enums.TestCaseExecutionStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateTestCaseResultRequest {

    @NotNull(message = "Test case status is required")
    private TestCaseExecutionStatus status;

    private String actualResult;

    private String comments;

    @NotNull(message = "Executed by user ID is required")
    @Positive(message = "User ID must be positive")
    private Long executedBy;
}