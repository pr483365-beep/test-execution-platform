package com.ramya.shop.reportingservice.service.pdf;

import com.ramya.shop.reportingservice.dto.execution.TestExecutionResponse;
import com.ramya.shop.reportingservice.exception.ReportGenerationException;
import com.ramya.shop.reportingservice.service.pdf.model.ExecutionSummary;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ExecutionSummaryCalculatorTest {

    private final ExecutionSummaryCalculator calculator =
            new ExecutionSummaryCalculator();

    private TestExecutionResponse createExecution(
            Integer total,
            Integer passed,
            Integer failed,
            Integer blocked) {

        TestExecutionResponse execution =
                new TestExecutionResponse();

        execution.setTotalTestCases(total);
        execution.setPassedCount(passed);
        execution.setFailedCount(failed);
        execution.setBlockedCount(blocked);

        return execution;
    }

    @Test
    void shouldCalculateExecutionSummary() {

        TestExecutionResponse execution =
                createExecution(20, 14, 3, 2);

        ExecutionSummary summary =
                calculator.calculate(execution);

        assertEquals(20, summary.totalTestCases());
        assertEquals(14, summary.passedCount());
        assertEquals(3, summary.failedCount());
        assertEquals(2, summary.blockedCount());
        assertEquals(1, summary.notRunCount());
        assertEquals(70.0, summary.passPercentage(), 0.001);
    }

    @Test
    void shouldCalculateAllPassedExecution() {

        ExecutionSummary summary =
                calculator.calculate(
                        createExecution(10, 10, 0, 0)
                );

        assertEquals(0, summary.notRunCount());
        assertEquals(100.0, summary.passPercentage(), 0.001);
    }

    @Test
    void shouldCalculateAllFailedExecution() {

        ExecutionSummary summary =
                calculator.calculate(
                        createExecution(10, 0, 10, 0)
                );

        assertEquals(10, summary.failedCount());
        assertEquals(0, summary.notRunCount());
        assertEquals(0.0, summary.passPercentage(), 0.001);
    }

    @Test
    void shouldCalculateAllNotRunExecution() {

        ExecutionSummary summary =
                calculator.calculate(
                        createExecution(10, 0, 0, 0)
                );

        assertEquals(10, summary.notRunCount());
        assertEquals(0.0, summary.passPercentage(), 0.001);
    }

    @Test
    void shouldHandleZeroTestCases() {

        ExecutionSummary summary =
                calculator.calculate(
                        createExecution(0, 0, 0, 0)
                );

        assertEquals(0, summary.totalTestCases());
        assertEquals(0, summary.notRunCount());
        assertEquals(0.0, summary.passPercentage(), 0.001);
    }

    @Test
    void shouldRejectInconsistentCounts() {

        TestExecutionResponse execution =
                createExecution(10, 8, 4, 1);

        assertThrows(
                ReportGenerationException.class,
                () -> calculator.calculate(execution)
        );
    }

    @Test
    void shouldRejectNegativeCount() {

        TestExecutionResponse execution =
                createExecution(10, -1, 3, 2);

        assertThrows(
                ReportGenerationException.class,
                () -> calculator.calculate(execution)
        );
    }

    @Test
    void shouldRejectNullCount() {

        TestExecutionResponse execution =
                createExecution(10, null, 3, 2);

        assertThrows(
                ReportGenerationException.class,
                () -> calculator.calculate(execution)
        );
    }

    @Test
    void shouldRejectNullExecution() {

        assertThrows(
                ReportGenerationException.class,
                () -> calculator.calculate(null)
        );
    }
}