package com.ramya.shop.notificationservice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ExecutionServiceApiResponse<T> {

    private Integer status;

    private String message;

    private T data;
}