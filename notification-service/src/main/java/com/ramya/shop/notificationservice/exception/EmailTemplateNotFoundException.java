package com.ramya.shop.notificationservice.exception;

public class EmailTemplateNotFoundException extends RuntimeException{

    public EmailTemplateNotFoundException(String message){
        super(message);
    }
}
