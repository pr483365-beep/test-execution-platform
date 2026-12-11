package com.ramya.shop.reportingservice.handler;

import com.ramya.shop.reportingservice.dto.ApiResponse;
import com.ramya.shop.reportingservice.exception.ReportStorageException;
import com.ramya.shop.reportingservice.exception.ServiceUnavailableException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler exceptionHandler;

    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {

        exceptionHandler = new GlobalExceptionHandler();

        response = new MockHttpServletResponse();
    }

    private void preparePdfResponse() {

        response.setStatus(200);

        response.setContentType("application/pdf");

        response.setContentLengthLong(2048L);

        response.setHeader(
                HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"report.pdf\""
        );
    }

    private void assertPdfHeadersCleared() {

        assertNull(response.getHeader(
                HttpHeaders.CONTENT_DISPOSITION
        ));

        assertNull(response.getHeader(
                HttpHeaders.CONTENT_LENGTH
        ));

        assertNull(response.getContentType());
    }

    @Test
    void shouldHandleReportStorageException() {

        preparePdfResponse();

        ResponseEntity<ApiResponse<Void>> result =
                exceptionHandler.handleReportStorage(
                        new ReportStorageException(
                                "Stored report is missing"
                        ),
                        response
                );

        assertNotNull(result);

        assertEquals(
                HttpStatus.INTERNAL_SERVER_ERROR,
                result.getStatusCode()
        );

        assertEquals(
                MediaType.APPLICATION_JSON,
                result.getHeaders().getContentType()
        );

        assertNotNull(result.getBody());

        assertPdfHeadersCleared();
    }

    @Test
    void shouldHandleServiceUnavailableException() {

        preparePdfResponse();

        ResponseEntity<ApiResponse<Void>> result =
                exceptionHandler.handleServiceUnavailable(
                        new ServiceUnavailableException(
                                "Storage unavailable",
                                new IOException("Connection failed")
                        ),
                        response
                );

        assertNotNull(result);

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                result.getStatusCode()
        );

        assertEquals(
                MediaType.APPLICATION_JSON,
                result.getHeaders().getContentType()
        );

        assertPdfHeadersCleared();
    }

    @Test
    void shouldHandleExecutorRejection() {

        preparePdfResponse();

        ResponseEntity<ApiResponse<Void>> result =
                exceptionHandler.handleTaskRejected(
                        new TaskRejectedException(
                                "Executor queue is full"
                        ),
                        response
                );

        assertNotNull(result);

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                result.getStatusCode()
        );

        assertEquals(
                "5",
                result.getHeaders().getFirst("Retry-After")
        );

        assertEquals(
                MediaType.APPLICATION_JSON,
                result.getHeaders().getContentType()
        );

        assertPdfHeadersCleared();
    }

    @Test
    void shouldHandleAsyncRequestTimeout() {

        preparePdfResponse();

        ResponseEntity<ApiResponse<Void>> result =
                exceptionHandler.handleAsyncTimeout(
                        new AsyncRequestTimeoutException(),
                        response
                );

        assertNotNull(result);

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                result.getStatusCode()
        );

        assertEquals(
                MediaType.APPLICATION_JSON,
                result.getHeaders().getContentType()
        );

        assertPdfHeadersCleared();
    }

    @Test
    void shouldNotResetCommittedStorageErrorResponse()
            throws IOException {

        preparePdfResponse();

        response.getOutputStream().write(
                new byte[]{37, 80, 68, 70}
        );

        response.flushBuffer();

        assertTrue(response.isCommitted());

        ResponseEntity<ApiResponse<Void>> result =
                exceptionHandler.handleReportStorage(
                        new ReportStorageException(
                                "Storage read failed"
                        ),
                        response
                );

        assertNull(result);

        assertEquals(200, response.getStatus());

        assertEquals(
                "application/pdf",
                response.getContentType()
        );

        assertArrayEquals(
                new byte[]{37, 80, 68, 70},
                response.getContentAsByteArray()
        );
    }

    @Test
    void shouldNotResetCommittedServiceUnavailableResponse()
            throws IOException {

        preparePdfResponse();

        response.flushBuffer();

        ResponseEntity<ApiResponse<Void>> result =
                exceptionHandler.handleServiceUnavailable(
                        new ServiceUnavailableException(
                                "Storage unavailable",
                                new IOException("Network failure")
                        ),
                        response
                );

        assertNull(result);

        assertEquals(200, response.getStatus());

        assertEquals(
                "application/pdf",
                response.getContentType()
        );
    }

    @Test
    void shouldNotResetCommittedExecutorRejectionResponse()
            throws IOException {

        preparePdfResponse();

        response.flushBuffer();

        ResponseEntity<ApiResponse<Void>> result =
                exceptionHandler.handleTaskRejected(
                        new TaskRejectedException("Executor busy"),
                        response
                );

        assertNull(result);

        assertEquals(200, response.getStatus());
    }

    @Test
    void shouldNotResetCommittedTimeoutResponse()
            throws IOException {

        preparePdfResponse();

        response.flushBuffer();

        ResponseEntity<ApiResponse<Void>> result =
                exceptionHandler.handleAsyncTimeout(
                        new AsyncRequestTimeoutException(),
                        response
                );

        assertNull(result);

        assertEquals(200, response.getStatus());

        assertEquals(
                "application/pdf",
                response.getContentType()
        );
    }
}