package com.ramya.shop.executionservice.dto;

import lombok.Data;

@Data
public class TestSuiteSnapshotResponse {

    private Long id;
    private String name;
    private String description;
    private ProjectSnapshotResponse project;
}
