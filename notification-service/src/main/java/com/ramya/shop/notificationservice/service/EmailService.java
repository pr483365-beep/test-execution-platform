package com.ramya.shop.notificationservice.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender javaMailSender;

    @Value("${spring.mail.username}")
    private String senderEmail;

    public void sendEmail(String recipientEmail,
                          String subject,
                          String body) throws MessagingException {

        MimeMessage mimeMessage =
                javaMailSender.createMimeMessage();

        MimeMessageHelper helper =
                new MimeMessageHelper(mimeMessage, false, "UTF-8");

        helper.setFrom(senderEmail);
        helper.setTo(recipientEmail);
        helper.setSubject(subject);
        helper.setText(body, true);

        javaMailSender.send(mimeMessage);
    }

    public void sendEmailWithAttachment(

            String recipient,

            String subject,

            String body,

            String attachmentName,

            byte[] attachmentContent

    ) {

        if (attachmentContent == null
                || attachmentContent.length == 0) {

            throw new IllegalArgumentException(
                    "Email attachment cannot be empty"
            );
        }

        try {

            MimeMessage message =
                    javaMailSender.createMimeMessage();

            MimeMessageHelper helper =
                    new MimeMessageHelper(
                            message,
                            true,
                            StandardCharsets.UTF_8.name()
                    );

            helper.setFrom(senderEmail);

            helper.setTo(recipient);

            helper.setSubject(subject);

            helper.setText(body, true);

            helper.addAttachment(
                    attachmentName,
                    new ByteArrayResource(attachmentContent),
                    "application/pdf"
            );

            javaMailSender.send(message);

            log.info(
                    "Email with PDF attachment sent successfully"
            );

        } catch (MessagingException exception) {

            throw new IllegalStateException(
                    "Unable to prepare email with attachment",
                    exception
            );
        }
    }
}
