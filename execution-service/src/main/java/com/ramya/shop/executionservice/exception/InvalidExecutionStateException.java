package com.ramya.shop.executionservice.exception;

public class InvalidExecutionStateException extends RuntimeException {

    public InvalidExecutionStateException(String message) {
        super(message);
    }
}