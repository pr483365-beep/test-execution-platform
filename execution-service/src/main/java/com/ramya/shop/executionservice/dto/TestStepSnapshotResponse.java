package com.ramya.shop.executionservice.dto;

import lombok.Data;

@Data
public class TestStepSnapshotResponse {

    private Long id;
    private Integer stepNumber;
    private String action;
    private String input;
    private String expectedResult;
}