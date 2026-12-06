package com.unicare.presentation.controller;

import com.unicare.application.dto.request.BroadcastNotificationRequest;
import com.unicare.application.dto.response.BroadcastNotificationResponse;
import com.unicare.application.service.BroadcastNotificationService;
import com.unicare.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

/**
 * REST Controller quản trị phát thông báo diện rộng cho Phòng CTSV / Ban quản lý (/api/admin/broadcast-notifications).
 */
@RestController
@RequestMapping("/api/admin/broadcast-notifications")
@PreAuthorize("hasRole('BAN_QUAN_LY')")
public class BroadcastNotificationController {

    private final BroadcastNotificationService broadcastNotificationService;

    public BroadcastNotificationController(BroadcastNotificationService broadcastNotificationService) {
        this.broadcastNotificationService = broadcastNotificationService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<BroadcastNotificationResponse>>> getAllBroadcasts(Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        List<BroadcastNotificationResponse> items = broadcastNotificationService.getAllBroadcasts(currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách thông báo diện rộng thành công", items));
    }

    @GetMapping("/{id:\\d+}")
    public ResponseEntity<ApiResponse<BroadcastNotificationResponse>> getBroadcastById(
            @PathVariable Long id,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        BroadcastNotificationResponse response = broadcastNotificationService.getBroadcastById(id, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Lấy chi tiết thông báo diện rộng thành công", response));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<BroadcastNotificationResponse>> createBroadcast(
            @Valid @RequestBody BroadcastNotificationRequest request,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        BroadcastNotificationResponse response = broadcastNotificationService.createBroadcast(request, currentUsername);
        String message = "SENT".equalsIgnoreCase(response.getStatus())
                ? "Phát thông báo diện rộng thành công"
                : "Lưu nháp thông báo diện rộng thành công";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(message, response));
    }

    @PutMapping("/{id:\\d+}")
    public ResponseEntity<ApiResponse<BroadcastNotificationResponse>> updateBroadcast(
            @PathVariable Long id,
            @Valid @RequestBody BroadcastNotificationRequest request,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        BroadcastNotificationResponse response = broadcastNotificationService.updateBroadcast(id, request, currentUsername);
        String message = "SENT".equalsIgnoreCase(response.getStatus())
                ? "Cập nhật và phát thông báo diện rộng thành công"
                : "Cập nhật nháp thông báo diện rộng thành công";
        return ResponseEntity.ok(ApiResponse.success(message, response));
    }
}
