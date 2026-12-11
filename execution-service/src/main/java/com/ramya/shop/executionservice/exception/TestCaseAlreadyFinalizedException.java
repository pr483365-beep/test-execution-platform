package com.ramya.shop.executionservice.exception;

public class TestCaseAlreadyFinalizedException extends RuntimeException {

    public TestCaseAlreadyFinalizedException(String message) {
        super(message);
    }
}