package com.ramya.shop.executionservice.exception;

public class TestCaseNotFoundException extends  RuntimeException{

    public TestCaseNotFoundException(String message){
        super(message);
    }
}
