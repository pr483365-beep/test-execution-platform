package com.ramya.shop.reportingservice.event;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ExecutionCompletedEvent {

    private String eventId;

    private Long executionId;

    private String executionName;

    private Long projectId;

    private Long testSuiteId;

    private String environment;

    private Long startedBy;

    private Integer totalTestCases;

    private Integer passedCount;

    private Integer failedCount;

    private Integer blockedCount;

    private Integer notRunCount;

    private String status;

    private String startedAt;

    private String completedAt;

    private Long executionRevision;
}