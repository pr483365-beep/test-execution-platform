package com.ramya.shop.reportingservice.dto.execution;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ExecutionServiceApiResponse<T> {

    private int status;

    private String message;

    private T data;
}