package com.ramya.shop.reportingservice.listener;

import com.ramya.shop.reportingservice.event.ReportGeneratedEvent;
import com.ramya.shop.reportingservice.producer.ReportEventProducer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import static org.mockito.Mockito.*;

@SpringJUnitConfig(
        ReportGeneratedEventTransactionTest.TestConfig.class
)
class ReportGeneratedEventTransactionTest {

    @Configuration
    @EnableTransactionManagement
    @Import(ReportGeneratedEventListener.class)
    static class TestConfig {

        @Bean
        ReportEventProducer reportEventProducer() {

            return mock(ReportEventProducer.class);
        }

        @Bean
        AbstractPlatformTransactionManager transactionManager() {

            return new AbstractPlatformTransactionManager() {

                @Override
                protected Object doGetTransaction() {
                    return new Object();
                }

                @Override
                protected void doBegin(
                        Object transaction,
                        TransactionDefinition definition) {
                }

                @Override
                protected void doCommit(
                        DefaultTransactionStatus status) {
                }

                @Override
                protected void doRollback(
                        DefaultTransactionStatus status) {
                }
            };
        }
    }

    @Autowired
    private ApplicationEventPublisher publisher;

    @Autowired
    private ReportEventProducer producer;

    @Autowired
    private AbstractPlatformTransactionManager transactionManager;

    @BeforeEach
    void setUp() {

        reset(producer);
    }

    private ReportGeneratedEvent createEvent() {

        return new ReportGeneratedEvent(
                "event-101",
                101L,
                201L,
                1L,
                "Execution_SUMMARY_v1.pdf",
                "SUMMARY",
                "AUTOMATIC",
                301L,
                2048L,
                "2026-12-11T10:00:00"
        );
    }

    @Test
    void shouldPublishOnlyAfterCommit() {

        ReportGeneratedEvent event = createEvent();

        TransactionTemplate template =
                new TransactionTemplate(transactionManager);

        template.executeWithoutResult(status -> {

            publisher.publishEvent(event);

            verifyNoInteractions(producer);
        });

        verify(producer)
                .publishReportGeneratedEvent(event);
    }

    @Test
    void shouldNotPublishAfterRollback() {

        ReportGeneratedEvent event = createEvent();

        TransactionTemplate template =
                new TransactionTemplate(transactionManager);

        template.executeWithoutResult(status -> {

            publisher.publishEvent(event);

            status.setRollbackOnly();
        });

        verifyNoInteractions(producer);
    }

    @Test
    void shouldNotPublishWithoutTransaction() {

        publisher.publishEvent(createEvent());

        verifyNoInteractions(producer);
    }
}