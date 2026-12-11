package com.ramya.shop.reportingservice.exception;

public class ReportRegistrationConflictException
        extends RuntimeException {

    public ReportRegistrationConflictException(
            String message, Throwable cause) {

        super(message, cause);
    }
}