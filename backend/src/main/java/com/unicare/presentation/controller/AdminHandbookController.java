package com.unicare.presentation.controller;

import com.unicare.application.dto.request.HandbookRequest;
import com.unicare.application.dto.response.HandbookResponse;
import com.unicare.application.dto.response.UploadedImageResponse;
import com.unicare.application.service.HandbookService;
import com.unicare.application.service.ImageStorageService;
import com.unicare.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;
import java.util.List;
import java.util.Map;

/**
 * REST Controller quản trị Cẩm nang Sức khỏe Tinh thần dành cho Phòng CTSV (/api/admin/handbooks).
 */
@RestController
@RequestMapping("/api/admin/handbooks")
@PreAuthorize("hasRole('BAN_QUAN_LY')")
public class AdminHandbookController {

    private final HandbookService handbookService;
    private final ImageStorageService imageStorageService;
    private final String handbookFolder;

    public AdminHandbookController(HandbookService handbookService) {
        this(handbookService, null, "unicare/handbooks");
    }

    @Autowired
    public AdminHandbookController(
            HandbookService handbookService,
            ImageStorageService imageStorageService,
            @Value("${app.cloudinary.handbook-folder:unicare/handbooks}") String handbookFolder) {
        this.handbookService = handbookService;
        this.imageStorageService = imageStorageService;
        this.handbookFolder = handbookFolder;
    }

    /**
     * Tải ảnh minh họa cho bài viết cẩm nang lên Cloudinary.
     * POST /api/admin/handbooks/images
     */
    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<UploadedImageResponse>> uploadHandbookImage(
            @RequestParam("file") MultipartFile file) {
        UploadedImageResponse uploaded = imageStorageService.uploadImage(file, handbookFolder);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Tải ảnh minh họa cẩm nang thành công", uploaded));
    }

    /**
     * Lấy danh sách toàn bộ bài viết cẩm nang (bao gồm PUBLISHED và HIDDEN).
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
     * Xem chi tiết bài viết cẩm nang (bao gồm bài đang ẩn).
     * GET /api/admin/handbooks/{id}
     */
    @GetMapping("/{id:\\d+}")
    public ResponseEntity<ApiResponse<HandbookResponse>> getHandbookById(@PathVariable Long id) {
        HandbookResponse handbook = handbookService.getHandbookByIdForAdmin(id);
        return ResponseEntity.ok(ApiResponse.success("Lấy chi tiết bài viết cẩm nang thành công", handbook));
    }

    /**
     * Tạo mới bài viết cẩm nang sức khỏe tinh thần.
     * POST /api/admin/handbooks
     */
    @PostMapping
    public ResponseEntity<ApiResponse<HandbookResponse>> createHandbook(
            @Valid @RequestBody HandbookRequest request,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        HandbookResponse created = handbookService.createHandbook(request, currentUsername);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Đăng tải bài viết cẩm nang thành công", created));
    }

    /**
     * Cập nhật nội dung bài viết cẩm nang.
     * PUT /api/admin/handbooks/{id}
     */
    @PutMapping("/{id:\\d+}")
    public ResponseEntity<ApiResponse<HandbookResponse>> updateHandbook(
            @PathVariable Long id,
            @Valid @RequestBody HandbookRequest request,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        HandbookResponse updated = handbookService.updateHandbook(id, request, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Cập nhật bài viết cẩm nang thành công", updated));
    }

    /**
     * Chuyển đổi trạng thái bài viết cẩm nang (PUBLISHED / HIDDEN).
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
