package com.unicare.domain.repository;

import com.unicare.domain.entity.NotificationRecipient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface NotificationRecipientRepository extends JpaRepository<NotificationRecipient, Long> {

    long countByNotificationId(Long notificationId);

    @Query("SELECT nr.notification.id, COUNT(nr.id) " +
           "FROM NotificationRecipient nr " +
           "WHERE nr.notification.id IN :notificationIds " +
           "GROUP BY nr.notification.id")
    List<Object[]> countRecipientsByNotificationIds(@Param("notificationIds") Collection<Long> notificationIds);

    boolean existsByNotificationIdAndUserId(Long notificationId, Long userId);
}
