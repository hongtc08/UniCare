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
import org.springframework.web.bind.annotation.GetMapping;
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

/**
 * REST Controller cho Bác sĩ / Chuyên gia tâm lý soạn thảo và theo dõi trạng thái duyệt Cẩm nang (/api/doctor/handbooks).
 */
@RestController
@RequestMapping("/api/doctor/handbooks")
@PreAuthorize("hasRole('NHAN_VIEN_Y_TE')")
public class DoctorHandbookController {

    private final HandbookService handbookService;
    private final ImageStorageService imageStorageService;
    private final String handbookFolder;

    public DoctorHandbookController(HandbookService handbookService) {
        this(handbookService, null, "unicare/handbooks");
    }

    @Autowired
    public DoctorHandbookController(
            HandbookService handbookService,
            ImageStorageService imageStorageService,
            @Value("${app.cloudinary.handbook-folder:unicare/handbooks}") String handbookFolder) {
        this.handbookService = handbookService;
        this.imageStorageService = imageStorageService;
        this.handbookFolder = handbookFolder;
    }

    /**
     * Tải ảnh minh họa cho bài viết cẩm nang lên Cloudinary.
     * POST /api/doctor/handbooks/images
     */
    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<UploadedImageResponse>> uploadHandbookImage(
            @RequestParam("file") MultipartFile file) {
        UploadedImageResponse uploaded = imageStorageService.uploadImage(file, handbookFolder);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Tải ảnh minh họa cẩm nang thành công", uploaded));
    }

    /**
     * Lấy danh sách bài viết cẩm nang do chính bác sĩ đang đăng nhập tạo (kèm trạng thái duyệt và rejectReason).
     * GET /api/doctor/handbooks?keyword=...&topic=...&status=...
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<HandbookResponse>>> getMyHandbooks(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) String status,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        List<HandbookResponse> handbooks = handbookService.getDoctorHandbooks(currentUsername, keyword, topic, status);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách bài viết cẩm nang của chuyên gia thành công", handbooks));
    }

    /**
     * Xem chi tiết bài viết cẩm nang của chính bác sĩ.
     * GET /api/doctor/handbooks/{id}
     */
    @GetMapping("/{id:\\d+}")
    public ResponseEntity<ApiResponse<HandbookResponse>> getMyHandbookById(
            @PathVariable Long id,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        HandbookResponse handbook = handbookService.getDoctorHandbookById(id, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Lấy chi tiết bài viết cẩm nang thành công", handbook));
    }

    /**
     * Tạo mới bài viết cẩm nang và gửi duyệt Phòng CTSV (mặc định status = PENDING).
     * POST /api/doctor/handbooks
     */
    @PostMapping
    public ResponseEntity<ApiResponse<HandbookResponse>> createHandbook(
            @Valid @RequestBody HandbookRequest request,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        HandbookResponse created = handbookService.createDoctorHandbook(request, currentUsername);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Gửi bài viết cẩm nang chờ duyệt thành công", created));
    }

    /**
     * Chỉnh sửa bài viết khi đang PENDING, REJECTED hoặc PUBLISHED (tự chuyển về PENDING để Phòng CTSV duyệt lại).
     * PUT /api/doctor/handbooks/{id}
     */
    @PutMapping("/{id:\\d+}")
    public ResponseEntity<ApiResponse<HandbookResponse>> updateHandbook(
            @PathVariable Long id,
            @Valid @RequestBody HandbookRequest request,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        HandbookResponse updated = handbookService.updateDoctorHandbook(id, request, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Cập nhật bài viết cẩm nang và gửi Phòng CTSV duyệt lại thành công", updated));
    }
}
