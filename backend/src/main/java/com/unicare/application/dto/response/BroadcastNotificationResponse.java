package com.unicare.application.dto.response;

import com.unicare.domain.entity.Notification;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * DTO trả về thông tin thông báo diện rộng kèm tổng số sinh viên nhận (Contract D).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BroadcastNotificationResponse {

    private Long id;
    private String type;
    private String topic;
    private String title;
    private String content;
    private String targetScope;
    private String scopeValue;
    @Builder.Default
    private List<Integer> facultyIds = Collections.emptyList();
    private String status;
    private Long authorId;
    private String authorName;
    private long recipientCount;
    private OffsetDateTime createdAt;

    public static BroadcastNotificationResponse fromEntity(Notification notification, long recipientCount) {
        if (notification == null) {
            return null;
        }
        return BroadcastNotificationResponse.builder()
                .id(notification.getId())
                .type(notification.getType())
                .topic(notification.getTopic())
                .title(notification.getTitle())
                .content(notification.getContent())
                .targetScope(notification.getTargetScope())
                .scopeValue(notification.getScopeValue())
                .facultyIds(parseFacultyIds(notification.getTargetScope(), notification.getScopeValue()))
                .status(notification.getStatus())
                .authorId(notification.getAuthor() != null ? notification.getAuthor().getId() : null)
                .authorName(notification.getAuthor() != null ? notification.getAuthor().getFullName() : null)
                .recipientCount(recipientCount)
                .createdAt(notification.getCreatedAt())
                .build();
    }

    private static List<Integer> parseFacultyIds(String targetScope, String scopeValue) {
        if (!"FACULTY".equalsIgnoreCase(targetScope) || scopeValue == null || scopeValue.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(scopeValue.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    try {
                        return Integer.valueOf(s);
                    } catch (NumberFormatException ex) {
                        return null;
                    }
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }
}
