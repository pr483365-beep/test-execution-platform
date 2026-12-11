package com.ramya.shop.executionservice.dto;

import lombok.Data;
import java.util.List;

@Data
public class TestCaseSnapshotResponse {

    private Long id;
    private String title;
    private String description;
    private String preconditions;
    private String priority;
    private Long testSuiteId;
    private List<TestStepSnapshotResponse> steps;
}