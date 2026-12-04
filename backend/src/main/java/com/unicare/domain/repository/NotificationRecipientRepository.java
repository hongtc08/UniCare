package com.unicare.domain.repository;

import com.unicare.domain.entity.NotificationRecipient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface NotificationRecipientRepository extends JpaRepository<NotificationRecipient, Long> {

    long countByNotificationId(Long notificationId);

    boolean existsByNotificationIdAndUserId(Long notificationId, Long userId);
}
