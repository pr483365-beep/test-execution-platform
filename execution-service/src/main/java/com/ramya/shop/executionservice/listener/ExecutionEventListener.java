package com.ramya.shop.executionservice.listener;

import com.ramya.shop.executionservice.event.ExecutionCompletedEvent;
import com.ramya.shop.executionservice.event.ExecutionStartedEvent;
import com.ramya.shop.executionservice.producer.ExecutionEventProducer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class ExecutionEventListener {

    private final ExecutionEventProducer executionEventProducer;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleExecutionStartedEvent(ExecutionStartedEvent event) {

        try {
            executionEventProducer.publishExecutionStartedEvent(event);
        } catch (Exception exception) {
            log.error(
                    "Unable to publish event. Execution ID: {}",
                    event.getExecutionId(),
                    exception
            );
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleExecutionCompletedEvent(
            ExecutionCompletedEvent event) {

        try {
            executionEventProducer.publishExecutionCompletedEvent(event);

        } catch (Exception exception) {

            log.error(
                    "Unable to publish execution completed event. Execution ID: {}",
                    event.getExecutionId(),
                    exception
            );
        }
    }
}