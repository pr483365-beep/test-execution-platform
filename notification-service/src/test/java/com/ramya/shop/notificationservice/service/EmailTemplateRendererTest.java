package com.ramya.shop.notificationservice.service;

import com.ramya.shop.notificationservice.dto.RenderedEmailTemplate;
import com.ramya.shop.notificationservice.entity.EmailTemplate;
import com.ramya.shop.notificationservice.exception.EmailTemplateNotFoundException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailTemplateRendererTest {

    @Mock
    private EmailTemplateService emailTemplateService;

    @InjectMocks
    private EmailTemplateRenderer renderer;

    @Test
    void shouldRenderTemplateFromDatabase() {

        EmailTemplate template = mock(EmailTemplate.class);

        when(template.getSubject())
                .thenReturn("Execution - {{executionName}}");

        when(template.getBody())
                .thenReturn("<p>Hello {{userName}}</p>");

        when(emailTemplateService.getActiveTemplate(
                "EXECUTION_COMPLETED"
        )).thenReturn(template);

        RenderedEmailTemplate result =
                renderer.renderTemplate(
                        "EXECUTION_COMPLETED",
                        Map.of(
                                "executionName", "Login Testing",
                                "userName", "Tester"
                        )
                );

        assertEquals(
                "Execution - Login Testing",
                result.getSubject()
        );

        assertEquals(
                "<p>Hello Tester</p>",
                result.getBody()
        );
    }

    @Test
    void shouldEscapeHtmlInBody() {

        String result = renderer.renderBody(
                "<p>{{name}}</p>",
                Map.of("name", "<script>alert(1)</script>")
        );

        assertEquals(
                "<p>&lt;script&gt;alert(1)&lt;/script&gt;</p>",
                result
        );
    }

    @Test
    void shouldNotEscapeSubject() {

        assertEquals(
                "Login & Registration",
                renderer.renderSubject(
                        "{{name}}",
                        Map.of("name", "Login & Registration")
                )
        );
    }

    @Test
    void shouldReplaceRepeatedPlaceholders() {

        assertEquals(
                "Tester - Tester",
                renderer.renderSubject(
                        "{{name}} - {{name}}",
                        Map.of("name", "Tester")
                )
        );
    }

    @Test
    void shouldHandleSpecialReplacementCharacters() {

        assertEquals(
                "$100\\report",
                renderer.renderSubject(
                        "{{value}}",
                        Map.of("value", "$100\\report")
                )
        );
    }

    @Test
    void shouldRejectMissingPlaceholder() {

        assertThrows(
                IllegalArgumentException.class,
                () -> renderer.renderBody(
                        "{{userName}}",
                        Map.of()
                )
        );
    }

    @Test
    void shouldRejectNullPlaceholderValue() {

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("userName", null);

        assertThrows(
                IllegalArgumentException.class,
                () -> renderer.renderBody(
                        "{{userName}}",
                        placeholders
                )
        );
    }

    @Test
    void shouldRejectNullTemplate() {

        assertThrows(
                IllegalArgumentException.class,
                () -> renderer.renderSubject(
                        null,
                        Map.of()
                )
        );
    }

    @Test
    void shouldRejectBlankTemplate() {

        assertThrows(
                IllegalArgumentException.class,
                () -> renderer.renderBody(
                        " ",
                        Map.of()
                )
        );
    }

    @Test
    void shouldRejectNullPlaceholderMap() {

        assertThrows(
                IllegalArgumentException.class,
                () -> renderer.renderBody(
                        "Hello",
                        null
                )
        );
    }

    @Test
    void shouldRejectNewlineInSubject() {

        assertThrows(
                IllegalArgumentException.class,
                () -> renderer.renderSubject(
                        "{{name}}",
                        Map.of("name", "Hello\r\nInjected")
                )
        );
    }

    @Test
    void shouldPreserveTemplateWithoutPlaceholders() {

        assertEquals(
                "Execution completed",
                renderer.renderSubject(
                        "Execution completed",
                        Map.of()
                )
        );
    }

    @Test
    void shouldPropagateTemplateNotFoundException() {

        when(emailTemplateService.getActiveTemplate(
                "EXECUTION_COMPLETED"
        )).thenThrow(
                new EmailTemplateNotFoundException(
                        "Template not found"
                )
        );

        assertThrows(
                EmailTemplateNotFoundException.class,
                () -> renderer.renderTemplate(
                        "EXECUTION_COMPLETED",
                        Map.of()
                )
        );
    }
}