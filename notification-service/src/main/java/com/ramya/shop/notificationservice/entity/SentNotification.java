package com.ramya.shop.notificationservice.entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Entity
@Table(
        name = "sent_notifications",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_notification_key",
                        columnNames = "notification_key"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
public class SentNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(
            name = "notification_key",
            nullable = false,
            length = 150
    )
    private String notificationKey;

    @Column(nullable = false)
    private String eventId;

    @Column(nullable = false)
    private Long executionId;

    @Column(nullable = false)
    private Long reportId;

    @Column(nullable = false)
    private Long recipientId;

    @Column(nullable = false)
    private String notificationType;

    @Column(nullable = false)
    private LocalDateTime sentAt;

    @PrePersist
    public void prePersist() {

        sentAt = LocalDateTime.now(ZoneOffset.UTC);
    }
}