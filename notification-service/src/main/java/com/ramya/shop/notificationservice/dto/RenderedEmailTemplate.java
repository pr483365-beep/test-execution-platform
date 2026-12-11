package com.ramya.shop.notificationservice.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class RenderedEmailTemplate {

    private final String subject;
    private final String body;

}
