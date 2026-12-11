package com.ramya.shop.reportingservice.client;

import com.ramya.shop.reportingservice.dto.execution.ExecutionServiceApiResponse;
import com.ramya.shop.reportingservice.dto.execution.TestExecutionDetailsResponse;
import com.ramya.shop.reportingservice.dto.execution.TestExecutionResponse;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
        name = "execution-service",
        url = "${execution-service.url}"
)
public interface ExecutionServiceClient {

    @GetMapping("/api/executions/{executionId}")
    ExecutionServiceApiResponse<TestExecutionResponse>
    getExecutionById(
            @PathVariable("executionId") Long executionId
    );

    @GetMapping("/api/executions/{executionId}/details")
    ExecutionServiceApiResponse<TestExecutionDetailsResponse>
    getExecutionDetails(
            @PathVariable("executionId") Long executionId
    );
}