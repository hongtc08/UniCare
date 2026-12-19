package com.unicare.presentation.controller;

import com.unicare.application.dto.request.RejectHandbookRequest;
import com.unicare.application.dto.response.HandbookResponse;
import com.unicare.application.service.HandbookService;
import com.unicare.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;
import java.util.Map;

/**
 * REST Controller kiểm duyệt Cẩm nang Sức khỏe Tinh thần dành cho Phòng CTSV (/api/admin/handbooks).
 * Admin/CTSV chỉ duyệt/từ chối/ẩn/xóa bài do Chuyên gia soạn thảo, không tự viết bài cẩm nang mới.
 */
@RestController
@RequestMapping("/api/admin/handbooks")
@PreAuthorize("hasRole('BAN_QUAN_LY')")
public class AdminHandbookController {

    private final HandbookService handbookService;

    public AdminHandbookController(HandbookService handbookService) {
        this.handbookService = handbookService;
    }

    /**
     * Lấy danh sách toàn bộ bài viết cẩm nang (bao gồm PENDING, PUBLISHED, REJECTED, HIDDEN).
     * GET /api/admin/handbooks?keyword=...&topic=...&status=...
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<HandbookResponse>>> getAllHandbooks(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) String status) {
        List<HandbookResponse> handbooks = handbookService.getAllHandbooksForAdmin(keyword, topic, status);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách quản trị cẩm nang thành công", handbooks));
    }

    /**
     * Xem chi tiết bài viết cẩm nang để kiểm duyệt (bao gồm bài PENDING / REJECTED / HIDDEN).
     * GET /api/admin/handbooks/{id}
     */
    @GetMapping("/{id:\\d+}")
    public ResponseEntity<ApiResponse<HandbookResponse>> getHandbookById(@PathVariable Long id) {
        HandbookResponse handbook = handbookService.getHandbookByIdForAdmin(id);
        return ResponseEntity.ok(ApiResponse.success("Lấy chi tiết bài viết cẩm nang thành công", handbook));
    }

    /**
     * Phê duyệt bài viết cẩm nang đang chờ duyệt (PENDING -> PUBLISHED).
     * PATCH /api/admin/handbooks/{id}/approve
     */
    @PatchMapping("/{id:\\d+}/approve")
    public ResponseEntity<ApiResponse<HandbookResponse>> approveHandbook(
            @PathVariable Long id,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        HandbookResponse approved = handbookService.approveHandbook(id, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Phê duyệt và xuất bản bài viết cẩm nang thành công", approved));
    }

    /**
     * Từ chối bài viết cẩm nang đang chờ duyệt (PENDING -> REJECTED) kèm lý do bắt buộc.
     * PATCH /api/admin/handbooks/{id}/reject
     */
    @PatchMapping("/{id:\\d+}/reject")
    public ResponseEntity<ApiResponse<HandbookResponse>> rejectHandbook(
            @PathVariable Long id,
            @Valid @RequestBody RejectHandbookRequest request,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        HandbookResponse rejected = handbookService.rejectHandbook(id, request.getRejectReason(), currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Từ chối bài viết cẩm nang thành công", rejected));
    }

    /**
     * Chuyển đổi trạng thái hiển thị của bài đã xuất bản (PUBLISHED <-> HIDDEN).
     * PATCH /api/admin/handbooks/{id}/status
     */
    @PatchMapping("/{id:\\d+}/status")
    public ResponseEntity<ApiResponse<HandbookResponse>> updateHandbookStatus(
            @PathVariable Long id,
            @RequestParam(required = false) String status,
            @RequestBody(required = false) Map<String, String> body) {
        String effectiveStatus = (status != null && !status.isBlank())
                ? status
                : (body != null ? body.get("status") : null);
        HandbookResponse updated = handbookService.updateHandbookStatus(id, effectiveStatus);
        return ResponseEntity.ok(ApiResponse.success("Cập nhật trạng thái bài viết cẩm nang thành công", updated));
    }

    /**
     * Xóa bài viết cẩm nang.
     * DELETE /api/admin/handbooks/{id}
     */
    @DeleteMapping("/{id:\\d+}")
    public ResponseEntity<ApiResponse<Void>> deleteHandbook(@PathVariable Long id) {
        handbookService.deleteHandbook(id);
        return ResponseEntity.ok(ApiResponse.success("Xóa bài viết cẩm nang thành công", null));
    }
}
