package com.ramya.shop.executionservice.event;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ExecutionCompletedEvent {

    private final String eventId;

    private final Long executionId;

    private final String executionName;

    private final Long projectId;

    private final Long testSuiteId;

    private final String environment;

    private final Long startedBy;

    private final Integer totalTestCases;

    private final Integer passedCount;

    private final Integer failedCount;

    private final Integer blockedCount;

    private final Integer notRunCount;

    private final String status;

    private final String startedAt;

    private final String completedAt;

    private final Long executionRevision;
}