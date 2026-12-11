package com.ramya.shop.executionservice.handler;

import com.ramya.shop.executionservice.dto.ApiResponse;
import com.ramya.shop.executionservice.exception.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(InvalidExecutionRequestException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidExecutionRequest(
            InvalidExecutionRequestException exception) {

        ApiResponse<Void> response = new ApiResponse<>(
                HttpStatus.BAD_REQUEST.value(),
                exception.getMessage(),
                null
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(ProjectNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingProject(
            ProjectNotFoundException exception) {

        ApiResponse<Void> response = new ApiResponse<>(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage(),
                null
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }


    @ExceptionHandler(TestCaseNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleTestCaseNotFoundScenario(
            TestCaseNotFoundException exception) {

        ApiResponse<Void> response = new ApiResponse<>(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage(),
                null
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(TestSuiteNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleTestSuiteNotFoundScenario(
            TestSuiteNotFoundException exception) {

        ApiResponse<Void> response = new ApiResponse<>(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage(),
                null
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(ExecutionNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleExecutionMissing(
            ExecutionNotFoundException exception) {

        ApiResponse<Void> response = new ApiResponse<>(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage(),
                null
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(InvalidExecutionStateException.class)
    public ResponseEntity<ApiResponse<Void>> handleFindingCompletedExecution(InvalidExecutionStateException exception) {

        ApiResponse<Void> response = new ApiResponse<>(
                HttpStatus.CONFLICT.value(),
                exception.getMessage(),
                null
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(TestExecutionResultNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidTestCase(TestExecutionResultNotFoundException exception) {

        ApiResponse<Void> response = new ApiResponse<>(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage(),
                null
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(TestStepExecutionResultNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidTestStep(TestStepExecutionResultNotFoundException exception) {

        ApiResponse<Void> response = new ApiResponse<>(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage(),
                null
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(TestCaseAlreadyFinalizedException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotRunTestCases(TestCaseAlreadyFinalizedException exception) {

        ApiResponse<Void> response = new ApiResponse<>(
                HttpStatus.CONFLICT.value(),
                exception.getMessage(),
                null
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(TestCaseAlreadyOpenException.class)
    public ResponseEntity<ApiResponse<Void>> handleTestCaseOpen(TestCaseAlreadyOpenException exception) {

        ApiResponse<Void> response = new ApiResponse<>(
                HttpStatus.CONFLICT.value(),
                exception.getMessage(),
                null
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

}
