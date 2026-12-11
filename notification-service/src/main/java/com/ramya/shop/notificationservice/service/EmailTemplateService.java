package com.ramya.shop.notificationservice.service;

import com.ramya.shop.notificationservice.entity.EmailTemplate;
import com.ramya.shop.notificationservice.exception.EmailTemplateNotFoundException;
import com.ramya.shop.notificationservice.repository.EmailTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailTemplateService {

    private final EmailTemplateRepository emailTemplateRepository;

    public EmailTemplate getActiveTemplate(String templateCode) {

        return emailTemplateRepository
                .findByTemplateCodeAndIsActiveTrue(templateCode)
                .orElseThrow(() -> new EmailTemplateNotFoundException(
                        "Active email template not found: " + templateCode
                ));
    }


}

