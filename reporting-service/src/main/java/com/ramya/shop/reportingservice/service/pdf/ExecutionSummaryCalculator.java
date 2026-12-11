package com.ramya.shop.reportingservice.service.pdf;

import com.ramya.shop.reportingservice.dto.execution.TestExecutionResponse;
import com.ramya.shop.reportingservice.exception.ReportGenerationException;
import com.ramya.shop.reportingservice.service.pdf.model.ExecutionSummary;
import org.springframework.stereotype.Component;

@Component
public class ExecutionSummaryCalculator {

    public ExecutionSummary calculate(
            TestExecutionResponse execution) {

        if (execution == null) {
            throw new ReportGenerationException(
                    "Execution data must not be null"
            );
        }

        int totalTestCases = validateCount(
                execution.getTotalTestCases(),
                "Total test cases"
        );

        int passedCount = validateCount(
                execution.getPassedCount(),
                "Passed count"
        );

        int failedCount = validateCount(
                execution.getFailedCount(),
                "Failed count"
        );

        int blockedCount = validateCount(
                execution.getBlockedCount(),
                "Blocked count"
        );

        long finalizedCount =
                (long) passedCount
                        + failedCount
                        + blockedCount;

        if (finalizedCount > totalTestCases) {

            throw new ReportGenerationException(
                    "Execution result counts exceed total test cases"
            );
        }

        int notRunCount =
                totalTestCases - (int) finalizedCount;

        double passPercentage = totalTestCases == 0
                ? 0.0
                : (passedCount * 100.0) / totalTestCases;

        return new ExecutionSummary(
                totalTestCases,
                passedCount,
                failedCount,
                blockedCount,
                notRunCount,
                passPercentage
        );
    }

    private int validateCount(
            Integer count,
            String fieldName) {

        if (count == null) {

            throw new ReportGenerationException(
                    fieldName + " must not be null"
            );
        }

        if (count < 0) {

            throw new ReportGenerationException(
                    fieldName + " must not be negative"
            );
        }

        return count;
    }
}