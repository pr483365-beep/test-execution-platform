package com.ramya.shop.executionservice.event;

import lombok.AllArgsConstructor;
import lombok.Getter;


@Getter
@AllArgsConstructor
public class ExecutionStartedEvent {

        private final String eventId;
        private final Long executionId;
        private final String executionName;
        private final Long projectId;
        private final String environment;
        private final Long startedBy;
        private final String userName;
        private final String email;
        private final Integer totalTestCases;
        private final String status;
        private final String startedAt;
    }

