package com.ramya.shop.executionservice.exception;

public class TestCaseAlreadyOpenException extends RuntimeException {

    public TestCaseAlreadyOpenException(String message) {
        super(message);
    }
}