/**
 * REST Controller cung cấp các API Chuông thông báo cá nhân cho mọi vai trò đã đăng nhập (/api/notifications - UC-02.A).
 */
package com.unicare.presentation.controller;

import com.unicare.application.dto.response.NotificationItemResponse;
import com.unicare.application.dto.response.NotificationListResponse;
import com.unicare.application.service.NotificationService;
import com.unicare.common.response.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@PreAuthorize("hasAnyRole('SINH_VIEN', 'NHAN_VIEN_Y_TE', 'BAN_QUAN_LY')")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<NotificationListResponse>> getMyNotifications(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(required = false) String type,
            Principal principal
    ) {
        String currentUsername = principal != null ? principal.getName() : null;
        NotificationListResponse response = notificationService.getMyNotifications(currentUsername, unreadOnly, type);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách thông báo thành công", response));
    }

    @PutMapping("/{id:\\d+}/read")
    public ResponseEntity<ApiResponse<NotificationItemResponse>> markAsRead(
            @PathVariable Long id,
            Principal principal
    ) {
        String currentUsername = principal != null ? principal.getName() : null;
        NotificationItemResponse response = notificationService.markAsRead(id, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Đã đánh dấu thông báo là đã đọc", response));
    }

    @PutMapping("/read-all")
    public ResponseEntity<ApiResponse<Map<String, Object>>> markAllAsRead(Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        int updatedCount = notificationService.markAllAsRead(currentUsername);
        Map<String, Object> payload = Map.of(
                "updatedCount", updatedCount,
                "unreadCount", 0L
        );
        return ResponseEntity.ok(ApiResponse.success("Đã đánh dấu tất cả thông báo là đã đọc", payload));
    }
}
