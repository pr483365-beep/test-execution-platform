package com.ramya.shop.reportingservice.handler;

import com.ramya.shop.reportingservice.dto.ApiResponse;
import com.ramya.shop.reportingservice.exception.*;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler({
            ReportNotFoundException.class,
            ExecutionNotFoundException.class,
            UserNotFoundException.class
    })
    public ResponseEntity<ApiResponse<Void>> handleNotFound(
            RuntimeException exception) {

        return buildErrorResponse(
                HttpStatus.NOT_FOUND,
                exception.getMessage()
        );
    }

    @ExceptionHandler({
            InvalidExecutionStateException.class,
            ReportNotReadyException.class
    })
    public ResponseEntity<ApiResponse<Void>> handleConflict(
            RuntimeException exception) {

        return buildErrorResponse(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );
    }

    @ExceptionHandler(ReportGenerationException.class)
    public ResponseEntity<ApiResponse<Void>> handleReportGeneration(
            ReportGenerationException exception) {

        log.error("Report generation failed", exception);

        return buildErrorResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to generate execution report"
        );
    }

    @ExceptionHandler(ServiceUnavailableException.class)
    public ResponseEntity<ApiResponse<Void>> handleServiceUnavailable(
            ServiceUnavailableException exception,
            HttpServletResponse response
    ) {

        log.error(
                "Dependent service is unavailable",
                exception
        );

        if (!prepareErrorResponse(response)) {

            return null;
        }

        return buildErrorResponse(
                HttpStatus.SERVICE_UNAVAILABLE,
                "A dependent service is temporarily unavailable"
        );
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>>
    handleValidationException(
            MethodArgumentNotValidException exception) {

        Map<String, String> errors = new LinkedHashMap<>();

        exception.getBindingResult()
                .getFieldErrors()
                .forEach(error ->
                        errors.putIfAbsent(
                                error.getField(),
                                error.getDefaultMessage()
                        )
                );

        return ResponseEntity.badRequest().body(
                new ApiResponse<>(
                        HttpStatus.BAD_REQUEST.value(),
                        "Validation failed",
                        errors
                )
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidRequestBody(
            HttpMessageNotReadableException exception) {

        return buildErrorResponse(
                HttpStatus.BAD_REQUEST,
                "Invalid request body or unsupported field value"
        );
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception) {

        return buildErrorResponse(
                HttpStatus.BAD_REQUEST,
                "Invalid value for parameter: " + exception.getName()
        );
    }

    private ResponseEntity<ApiResponse<Void>> buildErrorResponse(
            HttpStatus status,
            String message
    ) {

        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .body(
                        new ApiResponse<>(
                                status.value(),
                                message,
                                null
                        )
                );
    }

    @ExceptionHandler(ReportRegistrationConflictException.class)
    public ResponseEntity<ApiResponse<Void>>
    handleReportRegistrationConflict(
            ReportRegistrationConflictException exception) {

        log.warn("Report registration conflict", exception);

        return buildErrorResponse(
                HttpStatus.CONFLICT,
                "Unable to register report due to concurrent "
                        + "requests. Please try again."
        );
    }

    private boolean prepareErrorResponse(
            HttpServletResponse response
    ) {

        if (response.isCommitted()) {

            return false;
        }

        response.reset();

        return true;
    }

    @ExceptionHandler(ReportStorageException.class)
    public ResponseEntity<ApiResponse<Void>> handleReportStorage(
            ReportStorageException exception,
            HttpServletResponse response
    ) {

        log.error(
                "Report storage operation failed",
                exception
        );

        if (!prepareErrorResponse(response)) {

            return null;
        }

        return buildErrorResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to process report storage operation"
        );
    }

    @ExceptionHandler(TaskRejectedException.class)
    public ResponseEntity<ApiResponse<Void>> handleTaskRejected(
            TaskRejectedException exception,
            HttpServletResponse response
    ) {

        log.warn(
                "Asynchronous request rejected due to executor overload",
                exception
        );

        if (!prepareErrorResponse(response)) {

            return null;
        }

        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_JSON)
                .header("Retry-After", "5")
                .body(
                        new ApiResponse<>(
                                HttpStatus.SERVICE_UNAVAILABLE.value(),
                                "Service is busy. Please try again later.",
                                null
                        )
                );
    }

    @ExceptionHandler(AsyncRequestTimeoutException.class)
    public ResponseEntity<ApiResponse<Void>> handleAsyncTimeout(
            AsyncRequestTimeoutException exception,
            HttpServletResponse response
    ) {

        log.warn("Asynchronous request timed out", exception);

        if (!prepareErrorResponse(response)) {

            return null;
        }

        return buildErrorResponse(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Request timed out. Please try again."
        );
    }
}