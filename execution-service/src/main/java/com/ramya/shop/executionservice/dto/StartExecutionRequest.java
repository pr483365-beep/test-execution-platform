package com.ramya.shop.executionservice.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class StartExecutionRequest {

    @NotNull(message = "Project ID is required")
    @Positive(message = "Project ID must be greater than zero")
    private Long projectId;

    @Positive(message = "Test Suite ID must be greater than zero")
    private Long testSuiteId;

    @NotBlank(message = "Execution name is required")
    @Size(max = 150, message = "Execution name cannot exceed 150 characters")
    private String executionName;

    @NotBlank(message = "Environment is required")
    @Size(max = 100, message = "Environment cannot exceed 100 characters")
    private String environment;

    private List<@NotNull @Positive Long> testCaseIds;

    @NotNull(message = "Started by user ID is required")
    @Positive(message = "User ID must be greater than zero")
    private Long startedBy;
}