package com.unicare.domain.repository;

import com.unicare.domain.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @Query("SELECT n FROM Notification n " +
           "LEFT JOIN FETCH n.author a " +
           "WHERE UPPER(n.targetScope) IN ('ALL', 'FACULTY') " +
           "ORDER BY n.createdAt DESC, n.id DESC")
    List<Notification> findBroadcastNotificationsOrderByCreatedAtDesc();

    @Query("SELECT n FROM Notification n " +
           "LEFT JOIN FETCH n.author a " +
           "WHERE n.id = :id")
    Optional<Notification> findByIdWithAuthor(@Param("id") Long id);
}
