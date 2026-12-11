package com.ramya.shop.executionservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AbortExecutionRequest {

    @NotBlank(message = "Abort reason is required")
    @Size(max = 500,
            message = "Abort reason cannot exceed 500 characters")
    private String abortReason;

    @NotNull(message = "Aborted by user ID is required")
    @Positive(message = "User ID must be positive")
    private Long abortedBy;
}