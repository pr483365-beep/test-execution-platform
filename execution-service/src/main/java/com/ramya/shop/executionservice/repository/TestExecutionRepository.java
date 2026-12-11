package com.ramya.shop.executionservice.repository;

import com.ramya.shop.executionservice.entity.TestExecution;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface TestExecutionRepository
        extends JpaRepository<TestExecution, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM TestExecution e WHERE e.id = :id")
    Optional<TestExecution> findByIdForUpdate(
            @Param("id") Long id);
}