package com.ramya.shop.reportingservice.service;

import com.ramya.shop.reportingservice.client.ExecutionServiceClient;
import com.ramya.shop.reportingservice.dto.execution.*;
import com.ramya.shop.reportingservice.exception.*;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExecutionDataService {

    private final ExecutionServiceClient executionServiceClient;

    private static final Set<String> REPORTABLE_STATUSES =
            Set.of(
                    "PASSED",
                    "FAILED",
                    "COMPLETED_WITH_ISSUES",
                    "ABORTED"
            );

    public TestExecutionResponse getExecutionMetadata(
            Long executionId) {

        try {

            ExecutionServiceApiResponse<TestExecutionResponse>
                    response = executionServiceClient
                    .getExecutionById(executionId);

            if (response == null
                    || response.getStatus() != 200
                    || response.getData() == null) {

                throw new ServiceUnavailableException(
                        "Invalid response received from Execution Service"
                );
            }

            TestExecutionResponse execution = response.getData();

            validateExecutionMetadata(executionId, execution);

            return execution;

        } catch (FeignException exception) {

            throw translateFeignException(
                    executionId, exception
            );
        }
    }

    public TestExecutionDetailsResponse getExecutionDetails(
            Long executionId) {

        try {

            ExecutionServiceApiResponse<TestExecutionDetailsResponse>
                    response = executionServiceClient
                    .getExecutionDetails(executionId);

            if (response == null
                    || response.getStatus() != 200
                    || response.getData() == null
                    || response.getData().getExecution() == null
                    || response.getData().getTestCaseResults() == null) {

                throw new ServiceUnavailableException(
                        "Invalid execution details received"
                );
            }

            TestExecutionDetailsResponse details =
                    response.getData();

            validateExecutionMetadata(
                    executionId,
                    details.getExecution()
            );

            return details;

        } catch (FeignException exception) {

            throw translateFeignException(
                    executionId, exception
            );
        }
    }

    private RuntimeException translateFeignException(
            Long executionId,
            FeignException exception) {

        if (exception.status() == 404) {

            return new ExecutionNotFoundException(
                    "Execution not found with ID: "
                            + executionId
            );
        }

        log.error(
                "Execution Service request failed. "
                        + "Execution ID: {}, HTTP status: {}",
                executionId,
                exception.status(),
                exception
        );

        return new ServiceUnavailableException(
                "Unable to retrieve execution information",
                exception
        );
    }

    private void validateExecutionMetadata(
            Long executionId,
            TestExecutionResponse execution) {

        if (!Objects.equals(
                executionId, execution.getId())) {

            throw new ServiceUnavailableException(
                    "Execution ID mismatch in service response"
            );
        }

        if (execution.getExecutionRevision() == null
                || execution.getExecutionRevision() < 1) {

            throw new ServiceUnavailableException(
                    "Invalid execution revision received"
            );
        }

        if (execution.getStatus() == null
                || execution.getStatus().isBlank()) {

            throw new ServiceUnavailableException(
                    "Execution status is missing"
            );
        }
    }

    public void validateReportEligibility(
            TestExecutionResponse execution) {

        if (execution.getStatus() == null
                || !REPORTABLE_STATUSES.contains(
                execution.getStatus())) {

            throw new InvalidExecutionStateException(
                    "Report cannot be generated for execution "
                            + execution.getId()
                            + " with status: "
                            + execution.getStatus()
            );
        }
    }

    public void validateExecutionRevision(
            Long expectedRevision,
            TestExecutionResponse execution) {

        if (!Objects.equals(
                expectedRevision,
                execution.getExecutionRevision())) {

            throw new InvalidExecutionStateException(
                    "Execution data has changed. "
                            + "Expected revision: "
                            + expectedRevision
                            + ", current revision: "
                            + execution.getExecutionRevision()
            );
        }
    }
}
