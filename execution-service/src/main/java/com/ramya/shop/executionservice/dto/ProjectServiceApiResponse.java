package com.ramya.shop.executionservice.dto;

import lombok.Data;

@Data
public class ProjectServiceApiResponse<T> {

    private int status;
    private String message;
    private T data;
}