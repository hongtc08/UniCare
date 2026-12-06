package com.unicare.domain.repository;

import com.unicare.domain.entity.NotificationRecipient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationRecipientRepository extends JpaRepository<NotificationRecipient, Long> {

    long countByNotificationId(Long notificationId);

    @Query("SELECT nr.notification.id, COUNT(nr.id) " +
           "FROM NotificationRecipient nr " +
           "WHERE nr.notification.id IN :notificationIds " +
           "GROUP BY nr.notification.id")
    List<Object[]> countRecipientsByNotificationIds(@Param("notificationIds") Collection<Long> notificationIds);

    boolean existsByNotificationIdAndUserId(Long notificationId, Long userId);

    @Query("SELECT nr FROM NotificationRecipient nr " +
           "JOIN FETCH nr.notification n " +
           "JOIN FETCH nr.user u " +
           "WHERE u.id = :userId " +
           "AND UPPER(n.status) = 'SENT' " +
           "AND (:unreadOnly = false OR nr.isRead = false) " +
           "AND (:type = '' OR UPPER(n.type) = :type) " +
           "ORDER BY n.createdAt DESC, nr.id DESC")
    List<NotificationRecipient> findSentNotificationsForUser(
            @Param("userId") Long userId,
            @Param("unreadOnly") boolean unreadOnly,
            @Param("type") String type
    );

    @Query("SELECT COUNT(nr) FROM NotificationRecipient nr " +
           "JOIN nr.notification n " +
           "WHERE nr.user.id = :userId " +
           "AND nr.isRead = false " +
           "AND UPPER(n.status) = 'SENT'")
    long countUnreadSentByUserId(@Param("userId") Long userId);

    @Query("SELECT nr FROM NotificationRecipient nr " +
           "JOIN FETCH nr.notification n " +
           "JOIN FETCH nr.user u " +
           "WHERE nr.id = :id")
    Optional<NotificationRecipient> findByIdWithDetails(@Param("id") Long id);

    @Query("SELECT nr FROM NotificationRecipient nr " +
           "JOIN FETCH nr.notification n " +
           "WHERE nr.user.id = :userId " +
           "AND nr.isRead = false " +
           "AND UPPER(n.status) = 'SENT'")
    List<NotificationRecipient> findUnreadSentByUserId(@Param("userId") Long userId);
}
