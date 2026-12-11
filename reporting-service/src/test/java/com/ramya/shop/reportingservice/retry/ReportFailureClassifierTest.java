package com.ramya.shop.reportingservice.retry;

import com.ramya.shop.reportingservice.enums.ReportFailureType;
import com.ramya.shop.reportingservice.exception.ExecutionNotFoundException;
import com.ramya.shop.reportingservice.exception.InvalidExecutionStateException;
import com.ramya.shop.reportingservice.exception.ReportStorageException;
import com.ramya.shop.reportingservice.exception.ServiceUnavailableException;

import feign.FeignException;
import feign.RetryableException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.exception.ApiCallTimeoutException;
import software.amazon.awssdk.core.exception.ApiCallAttemptTimeoutException;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.net.ConnectException;
import java.net.SocketTimeoutException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReportFailureClassifierTest {

    private ReportFailureClassifier failureClassifier;

    @BeforeEach
    void setUp() {
        failureClassifier = new ReportFailureClassifier();
    }

    @Test
    void shouldClassifyExecutionNotFoundAsPermanent() {

        ExecutionNotFoundException exception =
                new ExecutionNotFoundException(
                        "Execution not found"
                );

        assertEquals(
                ReportFailureType.PERMANENT,
                failureClassifier.classify(exception)
        );
    }

    @Test
    void shouldClassifyInvalidExecutionStateAsPermanent() {

        InvalidExecutionStateException exception =
                new InvalidExecutionStateException(
                        "Execution revision mismatch"
                );

        assertEquals(
                ReportFailureType.PERMANENT,
                failureClassifier.classify(exception)
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {408, 429, 500, 502, 503, 504})
    void shouldClassifyRetryableFeignStatusAsTransient(
            int statusCode
    ) {

        FeignException exception =
                mock(FeignException.class);

        when(exception.status()).thenReturn(statusCode);

        assertEquals(
                ReportFailureType.TRANSIENT,
                failureClassifier.classify(exception)
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 403, 404, 409, 422})
    void shouldClassifyNonRetryableFeignStatusAsPermanent(
            int statusCode
    ) {

        FeignException exception =
                mock(FeignException.class);

        when(exception.status()).thenReturn(statusCode);

        assertEquals(
                ReportFailureType.PERMANENT,
                failureClassifier.classify(exception)
        );
    }

    @Test
    void shouldClassifyFeignConnectionFailureAsTransient() {

        RetryableException exception =
                mock(RetryableException.class);

        when(exception.status()).thenReturn(-1);

        assertEquals(
                ReportFailureType.TRANSIENT,
                failureClassifier.classify(exception)
        );
    }

    @Test
    void shouldPrioritizeHttpStatusOverRetryableException() {

        RetryableException exception =
                mock(RetryableException.class);

        when(exception.status()).thenReturn(403);

        assertEquals(
                ReportFailureType.PERMANENT,
                failureClassifier.classify(exception)
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {408, 429, 500, 502, 503, 504})
    void shouldClassifyRetryableS3StatusAsTransient(
            int statusCode
    ) {

        S3Exception exception =
                mock(S3Exception.class);

        when(exception.statusCode()).thenReturn(statusCode);

        assertEquals(
                ReportFailureType.TRANSIENT,
                failureClassifier.classify(exception)
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 403, 404})
    void shouldClassifyNonRetryableS3StatusAsPermanent(
            int statusCode
    ) {

        S3Exception exception =
                mock(S3Exception.class);

        when(exception.statusCode()).thenReturn(statusCode);

        assertEquals(
                ReportFailureType.PERMANENT,
                failureClassifier.classify(exception)
        );
    }

    @Test
    void shouldClassifyS3ThrottlingAsTransient() {

        S3Exception exception =
                mock(S3Exception.class);

        when(exception.isThrottlingException())
                .thenReturn(true);

        assertEquals(
                ReportFailureType.TRANSIENT,
                failureClassifier.classify(exception)
        );
    }

    @Test
    void shouldClassifySocketTimeoutAsTransient() {

        assertEquals(
                ReportFailureType.TRANSIENT,
                failureClassifier.classify(
                        new SocketTimeoutException("Read timed out")
                )
        );
    }

    @Test
    void shouldClassifyConnectionFailureAsTransient() {

        assertEquals(
                ReportFailureType.TRANSIENT,
                failureClassifier.classify(
                        new ConnectException("Connection refused")
                )
        );
    }

    @Test
    void shouldClassifyApiCallTimeoutAsTransient() {

        ApiCallTimeoutException exception =
                mock(ApiCallTimeoutException.class);

        assertEquals(
                ReportFailureType.TRANSIENT,
                failureClassifier.classify(exception)
        );
    }

    @Test
    void shouldClassifyApiCallAttemptTimeoutAsTransient() {

        ApiCallAttemptTimeoutException exception =
                mock(ApiCallAttemptTimeoutException.class);

        assertEquals(
                ReportFailureType.TRANSIENT,
                failureClassifier.classify(exception)
        );
    }

    @Test
    void shouldClassifyWrappedFeignExceptionAsTransient() {

        FeignException feignException =
                mock(FeignException.class);

        when(feignException.status()).thenReturn(503);

        ServiceUnavailableException exception =
                new ServiceUnavailableException(
                        "Execution service unavailable",
                        feignException
                );

        assertEquals(
                ReportFailureType.TRANSIENT,
                failureClassifier.classify(exception)
        );
    }

    @Test
    void shouldClassifyWrappedS3AccessDeniedAsPermanent() {

        S3Exception s3Exception =
                mock(S3Exception.class);

        when(s3Exception.statusCode()).thenReturn(403);

        ReportStorageException exception =
                new ReportStorageException(
                        "Unable to upload report",
                        s3Exception
                );

        assertEquals(
                ReportFailureType.PERMANENT,
                failureClassifier.classify(exception)
        );
    }

    @Test
    void shouldClassifyDeeplyWrappedTimeoutAsTransient() {

        SocketTimeoutException timeoutException =
                new SocketTimeoutException("Read timed out");

        SdkClientException sdkException =
                SdkClientException.builder()
                        .message("AWS SDK request failed")
                        .cause(timeoutException)
                        .build();

        ReportStorageException exception =
                new ReportStorageException(
                        "Unable to upload report",
                        sdkException
                );

        assertEquals(
                ReportFailureType.TRANSIENT,
                failureClassifier.classify(exception)
        );
    }

    @Test
    void shouldClassifyUnexpectedExceptionAsUnknown() {

        NullPointerException exception =
                new NullPointerException("Unexpected error");

        assertEquals(
                ReportFailureType.UNKNOWN,
                failureClassifier.classify(exception)
        );
    }

    @Test
    void shouldNotRetryUnclassifiedSdkClientException() {

        SdkClientException exception =
                SdkClientException.builder()
                        .message("Unable to load credentials")
                        .build();

        assertEquals(
                ReportFailureType.UNKNOWN,
                failureClassifier.classify(exception)
        );
    }

    @Test
    void shouldClassifyStorageExceptionWithoutCauseAsUnknown() {

        ReportStorageException exception =
                new ReportStorageException(
                        "Unable to upload report"
                );

        assertEquals(
                ReportFailureType.UNKNOWN,
                failureClassifier.classify(exception)
        );
    }

    @Test
    void shouldClassifyNullExceptionAsUnknown() {

        assertEquals(
                ReportFailureType.UNKNOWN,
                failureClassifier.classify(null)
        );
    }

    @Test
    void shouldHandleCircularExceptionChain() {

        RuntimeException firstException =
                new RuntimeException("First exception");

        RuntimeException secondException =
                new RuntimeException("Second exception");

        firstException.initCause(secondException);

        secondException.initCause(firstException);

        assertTimeoutPreemptively(
                java.time.Duration.ofSeconds(1),
                () -> assertEquals(
                        ReportFailureType.UNKNOWN,
                        failureClassifier.classify(firstException)
                )
        );
    }


}