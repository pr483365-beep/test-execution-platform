package com.ramya.shop.executionservice.exception;

public class InvalidExecutionRequestException extends RuntimeException{

    public InvalidExecutionRequestException(String message){
        super(message);
    }
}
