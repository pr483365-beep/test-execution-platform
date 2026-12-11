package com.ramya.shop.executionservice.repository;

import com.ramya.shop.executionservice.entity.TestStepExecutionResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TestStepExecutionResultRepository
        extends JpaRepository<TestStepExecutionResult, Long> {

    List<TestStepExecutionResult>
    findAllByExecutionResultId(Long executionResultId);

    Optional<TestStepExecutionResult>
    findByIdAndExecutionResultId(
            Long id, Long executionResultId);

    List<TestStepExecutionResult>
    findAllByExecutionResultIdInOrderByStepNumberAsc(
            List<Long> executionResultIds);

}