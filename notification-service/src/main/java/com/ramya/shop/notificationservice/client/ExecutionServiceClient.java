package com.ramya.shop.notificationservice.client;

import com.ramya.shop.notificationservice.dto.ExecutionResponse;
import com.ramya.shop.notificationservice.dto.ExecutionServiceApiResponse;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
        name = "execution-service",
        url = "${services.execution-service.url}"
)
public interface ExecutionServiceClient {

    @GetMapping("/api/executions/{executionId}")
    ExecutionServiceApiResponse<ExecutionResponse>
    getExecutionById(
            @PathVariable("executionId") Long executionId
    );
}