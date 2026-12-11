package com.ramya.shop.notificationservice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ExecutionResponse {

    private Long id;

    private Long executionRevision;

    private String executionName;

    private String environment;

    private String status;

    private Long startedBy;

    private Integer totalTestCases;

    private Integer passedCount;

    private Integer failedCount;

    private Integer blockedCount;

    private String startedAt;

    private String completedAt;
}