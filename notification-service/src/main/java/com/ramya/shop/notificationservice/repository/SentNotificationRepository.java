package com.ramya.shop.notificationservice.repository;

import com.ramya.shop.notificationservice.entity.SentNotification;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SentNotificationRepository
        extends JpaRepository<SentNotification, Long> {

    boolean existsByNotificationKey(
            String notificationKey
    );
}