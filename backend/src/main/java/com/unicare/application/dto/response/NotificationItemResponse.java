/**
 * DTO biểu diễn từng thông báo cá nhân hiển thị trên Chuông thông báo & Danh sách thông báo (UC-02.A, Contract D).
 */
package com.unicare.application.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.unicare.domain.entity.Notification;
import com.unicare.domain.entity.NotificationRecipient;

import java.time.OffsetDateTime;

public class NotificationItemResponse {

    private Long id;
    private Long notificationId;
    private String type;
    private String topic;
    private String title;
    private String content;
    @JsonProperty("isRead")
    private Boolean isRead;
    private OffsetDateTime readAt;
    private OffsetDateTime createdAt;

    public NotificationItemResponse() {
    }

    public NotificationItemResponse(
            Long id,
            Long notificationId,
            String type,
            String topic,
            String title,
            String content,
            Boolean isRead,
            OffsetDateTime readAt,
            OffsetDateTime createdAt
    ) {
        this.id = id;
        this.notificationId = notificationId;
        this.type = type;
        this.topic = topic;
        this.title = title;
        this.content = content;
        this.isRead = isRead;
        this.readAt = readAt;
        this.createdAt = createdAt;
    }

    public static NotificationItemResponse fromEntity(NotificationRecipient recipient) {
        if (recipient == null) {
            return null;
        }
        Notification notification = recipient.getNotification();
        return new NotificationItemResponse(
                recipient.getId(),
                notification != null ? notification.getId() : null,
                notification != null ? notification.getType() : null,
                notification != null ? notification.getTopic() : null,
                notification != null ? notification.getTitle() : null,
                notification != null ? notification.getContent() : null,
                Boolean.TRUE.equals(recipient.getIsRead()),
                recipient.getReadAt(),
                notification != null ? notification.getCreatedAt() : null
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getNotificationId() {
        return notificationId;
    }

    public void setNotificationId(Long notificationId) {
        this.notificationId = notificationId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    @JsonProperty("isRead")
    public Boolean getIsRead() {
        return isRead;
    }

    @JsonProperty("isRead")
    public void setIsRead(Boolean isRead) {
        this.isRead = isRead;
    }

    public OffsetDateTime getReadAt() {
        return readAt;
    }

    public void setReadAt(OffsetDateTime readAt) {
        this.readAt = readAt;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
