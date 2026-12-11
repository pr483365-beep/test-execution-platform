package com.ramya.shop.notificationservice.service;

import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    @Mock
    private JavaMailSender javaMailSender;

    @InjectMocks
    private EmailService emailService;

    private MimeMessage message;

    private final byte[] pdfContent =
            "%PDF-test-content".getBytes(
                    StandardCharsets.UTF_8
            );

    @BeforeEach
    void setUp() {

        ReflectionTestUtils.setField(
                emailService,
                "senderEmail",
                "sender@example.com"
        );

        message = new MimeMessage(
                Session.getInstance(new Properties())
        );
    }

    @Test
    void shouldSendNormalHtmlEmail() throws Exception {

        when(javaMailSender.createMimeMessage())
                .thenReturn(message);

        emailService.sendEmail(
                "tester@example.com",
                "Execution Started",
                "<p>Execution started</p>"
        );

        message.saveChanges();

        assertEquals(
                "Execution Started",
                message.getSubject()
        );

        assertEquals(
                "tester@example.com",
                message.getRecipients(
                        Message.RecipientType.TO
                )[0].toString()
        );

        assertEquals(
                "sender@example.com",
                message.getFrom()[0].toString()
        );

        assertTrue(message.isMimeType("text/html"));

        assertEquals(
                "<p>Execution started</p>",
                message.getContent()
        );

        verify(javaMailSender).send(message);
    }

    @Test
    void shouldSendEmailWithCorrectPdfAttachment()
            throws Exception {

        when(javaMailSender.createMimeMessage())
                .thenReturn(message);

        emailService.sendEmailWithAttachment(
                "tester@example.com",
                "Execution Completed",
                "<p>Execution completed</p>",
                "summary.pdf",
                pdfContent
        );

        message.saveChanges();

        assertEquals(
                "Execution Completed",
                message.getSubject()
        );

        assertTrue(message.isMimeType("multipart/*"));

        Part attachment = findAttachment(message);

        assertNotNull(attachment);
        assertEquals("summary.pdf", attachment.getFileName());
        assertTrue(attachment.isMimeType("application/pdf"));

        try (var inputStream = attachment.getInputStream()) {

            assertArrayEquals(
                    pdfContent,
                    inputStream.readAllBytes()
            );
        }

        verify(javaMailSender).send(message);
    }

    private Part findAttachment(Part part)
            throws Exception {

        if (Part.ATTACHMENT.equalsIgnoreCase(
                part.getDisposition()
        )) {
            return part;
        }

        if (part.isMimeType("multipart/*")) {

            Multipart multipart =
                    (Multipart) part.getContent();

            for (int i = 0; i < multipart.getCount(); i++) {

                BodyPart bodyPart =
                        multipart.getBodyPart(i);

                Part attachment =
                        findAttachment(bodyPart);

                if (attachment != null) {
                    return attachment;
                }
            }
        }

        return null;
    }

    @Test
    void shouldRejectNullAttachment() {

        assertThrows(
                IllegalArgumentException.class,
                () -> emailService.sendEmailWithAttachment(
                        "tester@example.com",
                        "Subject",
                        "Body",
                        "summary.pdf",
                        null
                )
        );

        verifyNoInteractions(javaMailSender);
    }

    @Test
    void shouldRejectEmptyAttachment() {

        assertThrows(
                IllegalArgumentException.class,
                () -> emailService.sendEmailWithAttachment(
                        "tester@example.com",
                        "Subject",
                        "Body",
                        "summary.pdf",
                        new byte[0]
                )
        );

        verifyNoInteractions(javaMailSender);
    }

    @Test
    void shouldPropagateSmtpFailure() {

        when(javaMailSender.createMimeMessage())
                .thenReturn(message);

        doThrow(new MailSendException(
                "SMTP unavailable"
        )).when(javaMailSender).send(message);

        assertThrows(
                MailSendException.class,
                () -> emailService.sendEmailWithAttachment(
                        "tester@example.com",
                        "Subject",
                        "Body",
                        "summary.pdf",
                        pdfContent
                )
        );
    }

    @Test
    void shouldWrapMessagingExceptionForInvalidRecipient() {

        when(javaMailSender.createMimeMessage())
                .thenReturn(message);

        assertThrows(
                IllegalStateException.class,
                () -> emailService.sendEmailWithAttachment(
                        "invalid@@example.com",
                        "Subject",
                        "Body",
                        "summary.pdf",
                        pdfContent
                )
        );

        verify(javaMailSender, never())
                .send(any(MimeMessage.class));
    }
}