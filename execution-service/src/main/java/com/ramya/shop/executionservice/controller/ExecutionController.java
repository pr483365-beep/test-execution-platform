package com.ramya.shop.executionservice.controller;

import com.ramya.shop.executionservice.dto.*;
import com.ramya.shop.executionservice.service.ExecutionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/executions")
public class ExecutionController {

    private final ExecutionService executionService;

    public ExecutionController(ExecutionService executionService) {
        this.executionService = executionService;
    }

    @PostMapping("/start")
    public ResponseEntity<ApiResponse<TestExecutionResponse>> startExecution(
            @Valid @RequestBody StartExecutionRequest request) {

        ApiResponse<TestExecutionResponse> response = executionService.startExecution(request);

        return ResponseEntity.status(response.getStatus()).body(response);
    }

    @PatchMapping("/{executionId}/results/{resultId}/steps/{stepResultId}")
    public ResponseEntity<ApiResponse<TestStepExecutionResultResponse>>
    updateTestStepResult(
            @PathVariable Long executionId,
            @PathVariable Long resultId,
            @PathVariable Long stepResultId,
            @Valid @RequestBody UpdateTestStepResultRequest request) {

        ApiResponse<TestStepExecutionResultResponse> response =
                executionService.updateTestStepResult(
                        executionId,
                        resultId,
                        stepResultId,
                        request);

        return ResponseEntity.status(response.getStatus())
                .body(response);
    }

    @PatchMapping("/{executionId}/results/{resultId}")
    public ResponseEntity<ApiResponse<TestExecutionResultResponse>>
    updateTestCaseResult(
            @PathVariable Long executionId,
            @PathVariable Long resultId,
            @Valid @RequestBody UpdateTestCaseResultRequest request) {

        ApiResponse<TestExecutionResultResponse> response =
                executionService.updateTestCaseResult(
                        executionId,
                        resultId,
                        request);

        return ResponseEntity.status(response.getStatus())
                .body(response);
    }

    @PatchMapping("/{executionId}/results/{resultId}/reopen")
    public ResponseEntity<ApiResponse<TestExecutionResultResponse>>
    reopenTestCase(
            @PathVariable Long executionId,
            @PathVariable Long resultId) {

        ApiResponse<TestExecutionResultResponse> response =
                executionService.reopenTestCase(executionId, resultId);

        return ResponseEntity.status(response.getStatus())
                .body(response);
    }

    @PatchMapping("/{executionId}/complete")
    public ResponseEntity<ApiResponse<TestExecutionResponse>>
    completeExecution(@PathVariable Long executionId) {

        ApiResponse<TestExecutionResponse> response =
                executionService.completeExecution(executionId);

        return ResponseEntity.status(response.getStatus())
                .body(response);
    }

    @PatchMapping("/{executionId}/abort")
    public ResponseEntity<ApiResponse<TestExecutionResponse>>
    abortExecution(
            @PathVariable Long executionId,
            @Valid @RequestBody AbortExecutionRequest request) {

        ApiResponse<TestExecutionResponse> response =
                executionService.abortExecution(executionId, request);

        return ResponseEntity.status(response.getStatus())
                .body(response);
    }


    @GetMapping("/{executionId}/details")
    public ResponseEntity<ApiResponse<TestExecutionDetailsResponse>>
    getExecutionDetails(@PathVariable Long executionId) {

        ApiResponse<TestExecutionDetailsResponse> response =
                executionService.getExecutionDetails(executionId);

        return ResponseEntity.status(response.getStatus())
                .body(response);
    }

    @GetMapping("/{executionId}")
    public ResponseEntity<ApiResponse<TestExecutionResponse>>
    getExecutionById(
            @PathVariable Long executionId) {

        ApiResponse<TestExecutionResponse> response =
                executionService.getExecutionById(executionId);

        return ResponseEntity
                .status(response.getStatus())
                .body(response);
    }
}