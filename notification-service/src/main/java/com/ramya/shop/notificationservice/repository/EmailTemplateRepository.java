package com.ramya.shop.notificationservice.repository;

import com.ramya.shop.notificationservice.entity.EmailTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface EmailTemplateRepository
        extends JpaRepository<EmailTemplate, Long> {

    Optional<EmailTemplate> findByTemplateCodeAndIsActiveTrue(
            String templateCode
    );
}

