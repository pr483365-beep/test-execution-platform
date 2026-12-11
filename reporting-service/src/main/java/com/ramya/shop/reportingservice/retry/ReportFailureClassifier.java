package com.ramya.shop.reportingservice.retry;

import com.ramya.shop.reportingservice.enums.ReportFailureType;
import com.ramya.shop.reportingservice.exception.ExecutionNotFoundException;
import com.ramya.shop.reportingservice.exception.InvalidExecutionStateException;
import feign.FeignException;
import feign.RetryableException;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.ApiCallAttemptTimeoutException;
import software.amazon.awssdk.core.exception.ApiCallTimeoutException;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

@Component
public class ReportFailureClassifier {

    public ReportFailureType classify(Throwable exception) {

        if (exception == null) {
            return ReportFailureType.UNKNOWN;
        }

        Set<Throwable> visitedExceptions =
                Collections.newSetFromMap(
                        new IdentityHashMap<>()
                );

        Throwable currentException = exception;

        while (currentException != null
                && visitedExceptions.add(currentException)) {

            ReportFailureType failureType =
                    classifySingleException(currentException);

            if (failureType != ReportFailureType.UNKNOWN) {
                return failureType;
            }

            currentException = currentException.getCause();
        }

        return ReportFailureType.UNKNOWN;
    }

    private ReportFailureType classifySingleException(
            Throwable exception
    ) {

        if (exception instanceof ExecutionNotFoundException
                || exception instanceof InvalidExecutionStateException) {

            return ReportFailureType.PERMANENT;
        }

        if (exception instanceof FeignException feignException) {

            int statusCode = feignException.status();

            if (statusCode > 0) {
                return classifyHttpStatus(statusCode);
            }

            if (exception instanceof RetryableException) {
                return ReportFailureType.TRANSIENT;
            }
        }

        if (exception instanceof S3Exception s3Exception) {

            if (s3Exception.isThrottlingException()) {
                return ReportFailureType.TRANSIENT;
            }

            return classifyHttpStatus(
                    s3Exception.statusCode()
            );
        }

        if (exception instanceof SocketTimeoutException
                || exception instanceof ConnectException
                || exception instanceof ApiCallTimeoutException
                || exception instanceof ApiCallAttemptTimeoutException) {

            return ReportFailureType.TRANSIENT;
        }

        return ReportFailureType.UNKNOWN;
    }

    private ReportFailureType classifyHttpStatus(
            int statusCode
    ) {

        if (statusCode == 408
                || statusCode == 429
                || statusCode == 500
                || statusCode == 502
                || statusCode == 503
                || statusCode == 504) {

            return ReportFailureType.TRANSIENT;
        }

        if (statusCode >= 400 && statusCode < 500) {
            return ReportFailureType.PERMANENT;
        }

        return ReportFailureType.UNKNOWN;
    }
}