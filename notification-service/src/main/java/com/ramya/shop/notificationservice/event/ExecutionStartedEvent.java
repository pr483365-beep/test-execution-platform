package com.ramya.shop.notificationservice.event;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ExecutionStartedEvent {

    private String eventId;
    private Long executionId;
    private String executionName;
    private Long projectId;
    private String environment;
    private Long startedBy;
    private String userName;
    private String email;
    private Integer totalTestCases;
    private String status;
    private String startedAt;
}

