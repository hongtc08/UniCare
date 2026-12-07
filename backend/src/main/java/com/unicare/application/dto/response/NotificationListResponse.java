/**
 * DTO gói danh sách thông báo cá nhân kèm tổng số lượng thông báo chưa đọc (UC-02.A, Contract D).
 */
package com.unicare.application.dto.response;

import java.util.Collections;
import java.util.List;

public class NotificationListResponse {

    private long unreadCount;
    private List<NotificationItemResponse> items = Collections.emptyList();

    public NotificationListResponse() {
    }

    public NotificationListResponse(long unreadCount, List<NotificationItemResponse> items) {
        this.unreadCount = unreadCount;
        this.items = items != null ? items : Collections.emptyList();
    }

    public long getUnreadCount() {
        return unreadCount;
    }

    public void setUnreadCount(long unreadCount) {
        this.unreadCount = unreadCount;
    }

    public List<NotificationItemResponse> getItems() {
        return items;
    }

    public void setItems(List<NotificationItemResponse> items) {
        this.items = items != null ? items : Collections.emptyList();
    }
}
