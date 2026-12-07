/**
 * Interface nghiệp vụ Chuông thông báo cá nhân (UC-02.A).
 */
package com.unicare.application.service;

import com.unicare.application.dto.response.NotificationItemResponse;
import com.unicare.application.dto.response.NotificationListResponse;

public interface NotificationService {

    NotificationListResponse getMyNotifications(String currentUsername, boolean unreadOnly, String type);

    NotificationItemResponse markAsRead(Long recipientId, String currentUsername);

    int markAllAsRead(String currentUsername);
}
