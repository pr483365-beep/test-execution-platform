package com.ramya.shop.executionservice.service;

import com.ramya.shop.executionservice.client.ProjectServiceClient;
import com.ramya.shop.executionservice.client.UserServiceClient;
import com.ramya.shop.executionservice.dto.*;
import com.ramya.shop.executionservice.entity.TestExecution;
import com.ramya.shop.executionservice.entity.TestExecutionResult;
import com.ramya.shop.executionservice.entity.TestStepExecutionResult;
import com.ramya.shop.executionservice.enums.ExecutionStatus;
import com.ramya.shop.executionservice.enums.TestCaseExecutionStatus;
import com.ramya.shop.executionservice.event.ExecutionCompletedEvent;
import com.ramya.shop.executionservice.event.ExecutionStartedEvent;
import com.ramya.shop.executionservice.exception.*;
import com.ramya.shop.executionservice.repository.TestExecutionRepository;
import com.ramya.shop.executionservice.repository.TestExecutionResultRepository;
import com.ramya.shop.executionservice.repository.TestStepExecutionResultRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ExecutionService {

    private final ProjectServiceClient projectServiceClient;
    private final TestExecutionRepository testExecutionRepository;
    private final TestExecutionResultRepository testExecutionResultRepository;
    private final TestStepExecutionResultRepository testStepExecutionResultRepository;
    private final UserServiceClient userServiceClient;
    private final ApplicationEventPublisher applicationEventPublisher;

    public ExecutionService(
            ProjectServiceClient projectServiceClient,
            TestExecutionRepository testExecutionRepository,
            TestExecutionResultRepository testExecutionResultRepository,
            TestStepExecutionResultRepository testStepExecutionResultRepository,
            UserServiceClient userServiceClient, ApplicationEventPublisher applicationEventPublisher) {

        this.projectServiceClient = projectServiceClient;
        this.testExecutionRepository = testExecutionRepository;
        this.testExecutionResultRepository = testExecutionResultRepository;
        this.testStepExecutionResultRepository = testStepExecutionResultRepository;
        this.userServiceClient = userServiceClient;
        this.applicationEventPublisher = applicationEventPublisher;
    }

    @Transactional
    public ApiResponse<TestExecutionResponse> abortExecution(
            Long executionId,
            AbortExecutionRequest request) {

        // Validate user before acquiring the database lock
        UserResponse abortedByUser =
                userServiceClient.getUserById(request.getAbortedBy());

        // Validate execution and acquire pessimistic write lock
        TestExecution execution =
                validateExecutionForUpdate(executionId);

        // Recalculate the latest execution summary
        recalculateExecutionSummary(execution);

        // Update execution details
        execution.setStatus(ExecutionStatus.ABORTED);

        execution.setAbortReason(request.getAbortReason().trim());

        execution.setAbortedBy(abortedByUser.getId());

        execution.setCompletedAt(LocalDateTime.now());

        TestExecutionResponse response =
                buildExecutionResponse(execution);

        return new ApiResponse<>(
                HttpStatus.OK.value(),
                "Test execution aborted successfully",
                response);
    }

    private Map<Long, List<TestStepExecutionResult>>
    getStepsGroupedByResultId(
            List<TestExecutionResult> executionResults) {

        if (executionResults.isEmpty()) {
            return Map.of();
        }

        List<Long> executionResultIds = executionResults.stream()
                .map(TestExecutionResult::getId)
                .toList();

        List<TestStepExecutionResult> stepResults =
                testStepExecutionResultRepository
                        .findAllByExecutionResultIdInOrderByStepNumberAsc(
                                executionResultIds);

        return stepResults.stream()
                .collect(Collectors.groupingBy(
                        step -> step.getExecutionResult().getId()
                ));
    }

    @Transactional
    public ApiResponse<TestExecutionResponse> startExecution(
            StartExecutionRequest request) {

        validateExecutionRequest(request);

        UserResponse startedByUser =
                userServiceClient.getUserById(request.getStartedBy());

        List<TestCaseSnapshotResponse> eligibleTestCases = getEligibleTestCases(request);

        List<TestCaseSnapshotResponse> selectedTestCases = selectTestCases(request, eligibleTestCases);

        TestExecution savedExecution = createExecution(request, selectedTestCases);

        List<TestExecutionResult> savedResults = createExecutionResults(savedExecution, selectedTestCases);

        createStepExecutionResults(savedResults, selectedTestCases);

        TestExecutionResponse response = buildExecutionResponse(savedExecution);

        ExecutionStartedEvent event = new ExecutionStartedEvent(
                UUID.randomUUID().toString(),
                savedExecution.getId(),
                savedExecution.getExecutionName(),
                savedExecution.getProjectId(),
                savedExecution.getEnvironment(),
                savedExecution.getStartedBy(),
                startedByUser.getName(),
                startedByUser.getEmail(),
                savedExecution.getTotalTestCases(),
                savedExecution.getStatus().name(),
                savedExecution.getStartedAt().toString()
        );

        applicationEventPublisher.publishEvent(event);

        return new ApiResponse<>(
                HttpStatus.CREATED.value(),
                "Test execution started successfully",
                response
        );
    }

    private TestExecutionResponse buildExecutionResponse(TestExecution savedExecution) {

        return TestExecutionResponse.builder()
                .id(savedExecution.getId())
                .projectId(savedExecution.getProjectId())
                .testSuiteId(savedExecution.getTestSuiteId())
                .executionName(savedExecution.getExecutionName())
                .environment(savedExecution.getEnvironment())
                .status(savedExecution.getStatus())
                .startedBy(savedExecution.getStartedBy())
                .startedAt(savedExecution.getStartedAt())
                .completedAt(savedExecution.getCompletedAt())
                .totalTestCases(savedExecution.getTotalTestCases())
                .passedCount(savedExecution.getPassedCount())
                .failedCount(savedExecution.getFailedCount())
                .blockedCount(savedExecution.getBlockedCount())
                .abortReason(savedExecution.getAbortReason())
                .abortedBy(savedExecution.getAbortedBy())
                .executionRevision(savedExecution.getExecutionRevision())
                .build();
    }

    private void createStepExecutionResults(
            List<TestExecutionResult> savedResults,
            List<TestCaseSnapshotResponse> selectedTestCases) {

        List<TestStepExecutionResult> stepResults = new ArrayList<>();

        for (int i = 0; i < savedResults.size(); i++) {

            TestExecutionResult savedResult = savedResults.get(i);

            TestCaseSnapshotResponse originalCase = selectedTestCases.get(i);

            for (TestStepSnapshotResponse originalStep : originalCase.getSteps()) {

                TestStepExecutionResult stepResult = new TestStepExecutionResult();

                stepResult.setExecutionResult(savedResult);
                stepResult.setOriginalStepId(originalStep.getId());
                stepResult.setStepNumber(originalStep.getStepNumber());
                stepResult.setAction(originalStep.getAction());
                stepResult.setInput(originalStep.getInput());
                stepResult.setExpectedResult(originalStep.getExpectedResult());

                stepResults.add(stepResult);
            }
        }

        testStepExecutionResultRepository.saveAll(stepResults);
    }

    private List<TestExecutionResult> createExecutionResults(
            TestExecution savedExecution,
            List<TestCaseSnapshotResponse> selectedTestCases) {

        List<TestExecutionResult> executionResults = new ArrayList<>();

        for (TestCaseSnapshotResponse selectedCase : selectedTestCases) {

            TestExecutionResult executionResult = new TestExecutionResult();

            executionResult.setExecution(savedExecution);
            executionResult.setTestCaseId(selectedCase.getId());
            executionResult.setTestCaseTitle(selectedCase.getTitle());
            executionResult.setDescription(selectedCase.getDescription());
            executionResult.setPreconditions(selectedCase.getPreconditions());

            executionResults.add(executionResult);
        }

        return testExecutionResultRepository.saveAll(executionResults);
    }

    private TestExecution createExecution(
            StartExecutionRequest request,
            List<TestCaseSnapshotResponse> selectedTestCases) {

        TestExecution execution = new TestExecution();

        execution.setProjectId(request.getProjectId());
        execution.setTestSuiteId(request.getTestSuiteId());
        execution.setExecutionName(request.getExecutionName());
        execution.setEnvironment(request.getEnvironment());
        execution.setStartedBy(request.getStartedBy());

        execution.setTotalTestCases(selectedTestCases.size());

        return testExecutionRepository.save(execution);
    }

    private List<TestCaseSnapshotResponse> selectTestCases(StartExecutionRequest request, List<TestCaseSnapshotResponse> eligibleTestCases) {
        List<TestCaseSnapshotResponse> selectedTestCases = new ArrayList<>();

        if (request.getTestCaseIds() == null ||
                request.getTestCaseIds().isEmpty()) {

            // Execute all eligible test cases
            selectedTestCases = eligibleTestCases;

        } else {

            // Execute only the requested test cases
            for (Long testCaseId : request.getTestCaseIds()) {

                TestCaseSnapshotResponse selectedCase = eligibleTestCases.stream()
                        .filter(testCase -> testCase.getId().equals(testCaseId))
                        .findFirst()
                        .orElseThrow(() -> new InvalidExecutionRequestException("Test Case ID " + testCaseId +
                                " does not belong to the selected Project or Test Suite"));

                selectedTestCases.add(selectedCase);
            }
        }
        return selectedTestCases;
    }

    private List<TestCaseSnapshotResponse> getEligibleTestCases(
            StartExecutionRequest request) {
        if (request.getTestSuiteId() != null) {

            ProjectServiceApiResponse<TestSuiteSnapshotResponse> suiteResponse =
                    projectServiceClient.getTestSuiteById(request.getTestSuiteId());

            if (suiteResponse == null ||
                    suiteResponse.getData() == null ||
                    suiteResponse.getData().getProject() == null ||
                    suiteResponse.getData().getProject().getId() == null) {

                throw new InvalidExecutionRequestException("Test Suite details could not be retrieved");
            }

            if (!suiteResponse.getData().getProject().getId().equals(request.getProjectId())) {
                throw new InvalidExecutionRequestException("Test Suite does not belong to the provided Project");
            }
        }
        ProjectServiceApiResponse<List<TestCaseSnapshotResponse>> testCaseResponse =
                projectServiceClient.getAllTestCasesByProjectId(request.getProjectId());

        if (testCaseResponse.getData() == null) {
            throw new InvalidExecutionRequestException("Unable to retrieve test cases for the provided project");
        }

        List<TestCaseSnapshotResponse> projectTestCases = testCaseResponse.getData();
        List<TestCaseSnapshotResponse> eligibleTestCases;
        if (request.getTestSuiteId() != null) {
            eligibleTestCases = projectTestCases.stream()
                    .filter(testCase ->
                            request.getTestSuiteId().equals(testCase.getTestSuiteId()))
                    .toList();

            if (eligibleTestCases.isEmpty()) {
                throw new InvalidExecutionRequestException("The selected Test Suite does not contain any Test Cases");
            }
        } else {
            eligibleTestCases = projectTestCases;
        }
        return eligibleTestCases;
    }

    private void validateExecutionRequest(StartExecutionRequest request) {

        if (request.getTestSuiteId() == null && (request.getTestCaseIds() == null
                || request.getTestCaseIds().isEmpty())) {

            throw new InvalidExecutionRequestException(
                    "Either Test Suite ID or Test Case IDs must be provided"
            );
        }

        if (request.getTestCaseIds() != null && request.getTestCaseIds().stream().distinct().count()
                != request.getTestCaseIds().size()) {

            throw new InvalidExecutionRequestException(
                    "Duplicate Test Case IDs are not allowed"
            );
        }
    }

    private TestExecution validateExecutionForUpdate(Long executionId) {

        TestExecution execution = testExecutionRepository
                .findByIdForUpdate(executionId)
                .orElseThrow(() -> new ExecutionNotFoundException(
                        "Execution not found with ID: " + executionId));

        if (execution.getStatus() != ExecutionStatus.IN_PROGRESS) {

            throw new InvalidExecutionStateException(
                    "Cannot update results when execution status is: "
                            + execution.getStatus());
        }

        return execution;
    }

    private TestExecutionResult validateTestExecutionResult(
            Long executionId, Long resultId) {

        return testExecutionResultRepository
                .findByIdAndExecutionId(resultId, executionId)
                .orElseThrow(() ->
                        new TestExecutionResultNotFoundException(
                                "Test execution result with ID: " + resultId
                                        + " was not found under execution ID: "
                                        + executionId));
    }

    private TestStepExecutionResult validateTestStepExecutionResult(
            Long resultId, Long stepResultId) {

        return testStepExecutionResultRepository
                .findByIdAndExecutionResultId(stepResultId, resultId)
                .orElseThrow(() ->
                        new TestStepExecutionResultNotFoundException(
                                "Test step result with ID: " + stepResultId
                                        + " was not found under result ID: "
                                        + resultId));
    }

    @Transactional
    public ApiResponse<TestStepExecutionResultResponse> updateTestStepResult(
            Long executionId,
            Long resultId,
            Long stepResultId,
            UpdateTestStepResultRequest request) {

        validateExecutionForUpdate(executionId);

        TestExecutionResult executionResult =
                validateTestExecutionResult(executionId, resultId);

        validateTestCaseForUpdate(executionResult);

        TestStepExecutionResult stepResult =
                validateTestStepExecutionResult(resultId, stepResultId);

        stepResult.setStatus(request.getStatus());

        stepResult.setActualResult(request.getActualResult());

        TestStepExecutionResultResponse response =
                buildStepExecutionResultResponse(stepResult);

        return new ApiResponse<>(
                HttpStatus.OK.value(),
                "Test step result updated successfully",
                response);
    }

    private TestStepExecutionResultResponse buildStepExecutionResultResponse(TestStepExecutionResult stepResult) {

        return TestStepExecutionResultResponse.builder()
                .id(stepResult.getId())
                .executionResultId(stepResult.getExecutionResult().getId())
                .originalStepId(stepResult.getOriginalStepId())
                .stepNumber(stepResult.getStepNumber())
                .action(stepResult.getAction())
                .input(stepResult.getInput())
                .expectedResult(stepResult.getExpectedResult())
                .actualResult(stepResult.getActualResult())
                .status(stepResult.getStatus())
                .build();
    }

    private TestCaseExecutionStatus determineTestCaseStatus(
            List<TestStepExecutionResult> stepResults) {

        if (stepResults.stream().anyMatch(
                step -> step.getStatus() == TestCaseExecutionStatus.FAIL)) {

            return TestCaseExecutionStatus.FAIL;
        }

        if (stepResults.stream().anyMatch(
                step -> step.getStatus() == TestCaseExecutionStatus.BLOCKED)) {

            return TestCaseExecutionStatus.BLOCKED;
        }

        if (stepResults.stream().allMatch(
                step -> step.getStatus() == TestCaseExecutionStatus.PASS)) {

            return TestCaseExecutionStatus.PASS;
        }

        return TestCaseExecutionStatus.NOT_RUN;
    }

    private void validateTestCaseStatus(
            Long resultId,
            TestCaseExecutionStatus requestedStatus) {

        if (requestedStatus == null ||
                requestedStatus == TestCaseExecutionStatus.NOT_RUN) {

            throw new InvalidTestCaseStatusException(
                    "Test case status must be PASS, FAIL or BLOCKED");
        }

        List<TestStepExecutionResult> stepResults =
                testStepExecutionResultRepository
                        .findAllByExecutionResultId(resultId);

        if (stepResults.isEmpty()) {
            return;
        }

        TestCaseExecutionStatus derivedStatus =
                determineTestCaseStatus(stepResults);

        if (derivedStatus == TestCaseExecutionStatus.NOT_RUN) {

            throw new InvalidTestCaseStatusException(
                    "Test case cannot be finalized because "
                            + "some test steps have not been executed");
        }

        if (requestedStatus != derivedStatus) {

            throw new InvalidTestCaseStatusException(
                    "Requested test case status " + requestedStatus
                            + " does not match the derived status "
                            + derivedStatus);
        }
    }

    @Transactional
    public ApiResponse<TestExecutionResultResponse> updateTestCaseResult(
            Long executionId,
            Long resultId,
            UpdateTestCaseResultRequest request) {

        // Validate user before acquiring the database lock
        UserResponse executedByUser =
                userServiceClient.getUserById(request.getExecutedBy());

        // Acquire pessimistic write lock
        TestExecution execution =
                validateExecutionForUpdate(executionId);

        TestExecutionResult executionResult =
                validateTestExecutionResult(executionId, resultId);

        validateTestCaseForUpdate(executionResult);

        validateTestCaseStatus(resultId, request.getStatus());

        executionResult.setStatus(request.getStatus());

        executionResult.setActualResult(request.getActualResult());

        executionResult.setComments(request.getComments());

        executionResult.setExecutedBy(executedByUser.getId());

        executionResult.setExecutedAt(LocalDateTime.now());

        recalculateExecutionSummary(execution);

        TestExecutionResultResponse response =
                buildTestExecutionResultResponse(executionResult);

        return new ApiResponse<>(
                HttpStatus.OK.value(),
                "Test case result updated successfully",
                response);
    }


    @Transactional
    public ApiResponse<TestExecutionResponse> completeExecution(
            Long executionId) {

        TestExecution execution =
                validateExecutionForUpdate(executionId);

        recalculateExecutionSummary(execution);

        ExecutionStatus finalStatus =
                determineExecutionStatus(execution);

        execution.setStatus(finalStatus);

        execution.setCompletedAt(LocalDateTime.now());

        TestExecutionResponse response =
                buildExecutionResponse(execution);

        // Create execution completed event
        ExecutionCompletedEvent event =
                buildExecutionCompletedEvent(execution);

        // Publish Spring application event
        applicationEventPublisher.publishEvent(event);

        return new ApiResponse<>(
                HttpStatus.OK.value(),
                "Test execution completed successfully",
                response);
    }

    private ExecutionStatus determineExecutionStatus(
            TestExecution execution) {

        if (execution.getTotalTestCases() <= 0) {
            throw new InvalidExecutionStateException(
                    "Cannot complete an execution without test cases");
        }

        if (execution.getFailedCount() > 0) {
            return ExecutionStatus.FAILED;
        }

        if (execution.getPassedCount().equals(
                execution.getTotalTestCases())) {

            return ExecutionStatus.PASSED;
        }

        return ExecutionStatus.COMPLETED_WITH_ISSUES;
    }

    private void recalculateExecutionSummary(TestExecution execution) {

        List<TestExecutionResult> executionResults =
                testExecutionResultRepository
                        .findAllByExecutionId(execution.getId());

        int passedCount = (int) executionResults.stream()
                .filter(result ->
                        result.getStatus() == TestCaseExecutionStatus.PASS)
                .count();

        int failedCount = (int) executionResults.stream()
                .filter(result ->
                        result.getStatus() == TestCaseExecutionStatus.FAIL)
                .count();

        int blockedCount = (int) executionResults.stream()
                .filter(result ->
                        result.getStatus() == TestCaseExecutionStatus.BLOCKED)
                .count();

        execution.setPassedCount(passedCount);

        execution.setFailedCount(failedCount);

        execution.setBlockedCount(blockedCount);
    }

    private TestExecutionResultResponse buildTestExecutionResultResponse(
            TestExecutionResult result) {

        return TestExecutionResultResponse.builder()
                .id(result.getId())
                .executionId(result.getExecution().getId())
                .testCaseId(result.getTestCaseId())
                .testCaseTitle(result.getTestCaseTitle())
                .description(result.getDescription())
                .preconditions(result.getPreconditions())
                .status(result.getStatus())
                .actualResult(result.getActualResult())
                .comments(result.getComments())
                .executedBy(result.getExecutedBy())
                .executedAt(result.getExecutedAt())
                .build();
    }

    private void validateTestCaseForUpdate(TestExecutionResult executionResult) {

        if (executionResult.getStatus() != TestCaseExecutionStatus.NOT_RUN) {
            throw new TestCaseAlreadyFinalizedException("Test case result with ID: "
                    + executionResult.getId()
                    + " is already finalized with status: "
                    + executionResult.getStatus()
                    + ". Reopen the test case before modifying it.");
        }

    }

    @Transactional
    public ApiResponse<TestExecutionResultResponse> reopenTestCase(Long executionId, Long resultId) {

        TestExecution execution = validateExecutionForUpdate(executionId);

        TestExecutionResult executionResult = validateTestExecutionResult(executionId, resultId);

        if (executionResult.getStatus() == TestCaseExecutionStatus.NOT_RUN) {
            throw new TestCaseAlreadyOpenException("Test case result with ID: " + resultId + " is already open");

        }

        executionResult.setStatus(TestCaseExecutionStatus.NOT_RUN);

        executionResult.setActualResult(null);

        executionResult.setComments(null);

        executionResult.setExecutedBy(null);

        executionResult.setExecutedAt(null);

        recalculateExecutionSummary(execution);

        TestExecutionResultResponse response = buildTestExecutionResultResponse(executionResult);

        return new ApiResponse<>(HttpStatus.OK.value(), "Test case reopened successfully", response);
    }

    private TestExecutionResultDetailsResponse
    buildTestExecutionResultDetailsResponse(
            TestExecutionResult executionResult,
            List<TestStepExecutionResult> stepResults) {

        List<TestStepExecutionResultResponse> stepResponses =
                stepResults.stream()
                        .map(this::buildStepExecutionResultResponse)
                        .toList();

        return TestExecutionResultDetailsResponse.builder()
                .testCaseResult(
                        buildTestExecutionResultResponse(executionResult))
                .steps(stepResponses)
                .build();
    }

    private TestExecutionDetailsResponse buildExecutionDetailsResponse(
            TestExecution execution,
            List<TestExecutionResult> executionResults,
            Map<Long, List<TestStepExecutionResult>> stepsGroupedByResultId) {

        List<TestExecutionResultDetailsResponse> testCaseResults =
                executionResults.stream()
                        .map(result -> buildTestExecutionResultDetailsResponse(
                                result,
                                stepsGroupedByResultId.getOrDefault(
                                        result.getId(),
                                        List.of()
                                )
                        ))
                        .toList();

        return TestExecutionDetailsResponse.builder()
                .execution(buildExecutionResponse(execution))
                .testCaseResults(testCaseResults)
                .build();
    }

    @Transactional(readOnly = true)
    public ApiResponse<TestExecutionDetailsResponse> getExecutionDetails(
            Long executionId) {

        TestExecution execution = testExecutionRepository
                .findById(executionId)
                .orElseThrow(() -> new ExecutionNotFoundException(
                        "Execution not found with ID: " + executionId));

        List<TestExecutionResult> executionResults =
                testExecutionResultRepository
                        .findAllByExecutionId(executionId);

        Map<Long, List<TestStepExecutionResult>> stepsGroupedByResultId =
                getStepsGroupedByResultId(executionResults);

        TestExecutionDetailsResponse response =
                buildExecutionDetailsResponse(
                        execution,
                        executionResults,
                        stepsGroupedByResultId
                );

        return new ApiResponse<>(
                HttpStatus.OK.value(),
                "Execution details retrieved successfully",
                response);
    }

    private ExecutionCompletedEvent buildExecutionCompletedEvent(
            TestExecution execution) {

        int notRunCount = execution.getTotalTestCases()
                - execution.getPassedCount()
                - execution.getFailedCount()
                - execution.getBlockedCount();

        return new ExecutionCompletedEvent(
                UUID.randomUUID().toString(),
                execution.getId(),
                execution.getExecutionName(),
                execution.getProjectId(),
                execution.getTestSuiteId(),
                execution.getEnvironment(),
                execution.getStartedBy(),
                execution.getTotalTestCases(),
                execution.getPassedCount(),
                execution.getFailedCount(),
                execution.getBlockedCount(),
                notRunCount,
                execution.getStatus().name(),
                execution.getStartedAt().toString(),
                execution.getCompletedAt().toString(),
                execution.getExecutionRevision()
        );
    }

    @Transactional(readOnly = true)
    public ApiResponse<TestExecutionResponse> getExecutionById(
            Long executionId) {

        TestExecution execution = testExecutionRepository
                .findById(executionId)
                .orElseThrow(() ->
                        new ExecutionNotFoundException(
                                "Execution not found with ID: "
                                        + executionId
                        )
                );

        return new ApiResponse<>(
                HttpStatus.OK.value(),
                "Execution details retrieved successfully",
                buildExecutionResponse(execution)
        );
    }


}