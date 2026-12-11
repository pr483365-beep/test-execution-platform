package com.ramya.shop.executionservice.repository;

import com.ramya.shop.executionservice.entity.TestExecutionResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TestExecutionResultRepository
        extends JpaRepository<TestExecutionResult, Long> {

    List<TestExecutionResult> findAllByExecutionId(
            Long executionId);

    Optional<TestExecutionResult> findByIdAndExecutionId(
            Long id, Long executionId);
}