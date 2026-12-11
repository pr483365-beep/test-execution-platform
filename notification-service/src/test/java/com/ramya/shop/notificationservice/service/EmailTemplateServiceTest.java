package com.ramya.shop.notificationservice.service;

import com.ramya.shop.notificationservice.entity.EmailTemplate;
import com.ramya.shop.notificationservice.exception.EmailTemplateNotFoundException;
import com.ramya.shop.notificationservice.repository.EmailTemplateRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailTemplateServiceTest {

    @Mock
    private EmailTemplateRepository repository;

    @InjectMocks
    private EmailTemplateService service;

    @Test
    void shouldReturnActiveTemplate() {

        EmailTemplate template = new EmailTemplate();

        when(repository.findByTemplateCodeAndIsActiveTrue(
                "EXECUTION_COMPLETED"
        )).thenReturn(Optional.of(template));

        assertSame(
                template,
                service.getActiveTemplate(
                        "EXECUTION_COMPLETED"
                )
        );
    }

    @Test
    void shouldThrowExceptionWhenActiveTemplateNotFound() {

        when(repository.findByTemplateCodeAndIsActiveTrue(
                "EXECUTION_COMPLETED"
        )).thenReturn(Optional.empty());

        assertThrows(
                EmailTemplateNotFoundException.class,
                () -> service.getActiveTemplate(
                        "EXECUTION_COMPLETED"
                )
        );
    }
}