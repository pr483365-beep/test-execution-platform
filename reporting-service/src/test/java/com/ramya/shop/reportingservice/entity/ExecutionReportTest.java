package com.ramya.shop.reportingservice.entity;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class ExecutionReportTest {

    @Test
    void shouldInitializeTimestampsInUtcOnPersist() {

        ExecutionReport report = new ExecutionReport();

        LocalDateTime before =
                LocalDateTime.now(ZoneOffset.UTC);

        report.prePersist();

        LocalDateTime after =
                LocalDateTime.now(ZoneOffset.UTC);

        assertNotNull(report.getRequestedAt());

        assertNotNull(report.getUpdatedAt());

        assertEquals(
                report.getRequestedAt(),
                report.getUpdatedAt()
        );

        assertFalse(
                report.getRequestedAt().isBefore(before)
        );

        assertFalse(
                report.getRequestedAt().isAfter(after)
        );
    }

    @Test
    void shouldUpdateTimestampInUtcOnUpdate() {

        ExecutionReport report = new ExecutionReport();

        LocalDateTime originalTime =
                LocalDateTime.now(ZoneOffset.UTC)
                        .minusHours(1);

        report.setUpdatedAt(originalTime);

        LocalDateTime before =
                LocalDateTime.now(ZoneOffset.UTC);

        report.preUpdate();

        LocalDateTime after =
                LocalDateTime.now(ZoneOffset.UTC);

        assertTrue(
                report.getUpdatedAt().isAfter(originalTime)
        );

        assertFalse(
                report.getUpdatedAt().isBefore(before)
        );

        assertFalse(
                report.getUpdatedAt().isAfter(after)
        );
    }

    @Test
    void shouldNotModifyRequestedAtOnUpdate() {

        ExecutionReport report = new ExecutionReport();

        LocalDateTime originalRequestedAt =
                LocalDateTime.now(ZoneOffset.UTC)
                        .minusDays(1);

        report.setRequestedAt(originalRequestedAt);

        report.preUpdate();

        assertEquals(
                originalRequestedAt,
                report.getRequestedAt()
        );
    }
}