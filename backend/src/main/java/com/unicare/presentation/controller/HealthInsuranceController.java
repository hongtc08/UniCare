package com.unicare.presentation.controller;

import com.unicare.application.dto.request.HealthInsuranceRequest;
import com.unicare.application.dto.response.HealthInsuranceExtractionResponse;
import com.unicare.application.dto.response.HealthInsuranceResponse;
import com.unicare.application.dto.response.UploadedImageResponse;
import com.unicare.application.service.HealthInsuranceOcrService;
import com.unicare.application.service.HealthInsuranceService;
import com.unicare.application.service.ImageStorageService;
import com.unicare.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/health-insurances")
public class HealthInsuranceController {

    private final HealthInsuranceService healthInsuranceService;
    private final ImageStorageService imageStorageService;
    private final HealthInsuranceOcrService healthInsuranceOcrService;
    private final String bhytFolder;

    public HealthInsuranceController(HealthInsuranceService healthInsuranceService) {
        this(healthInsuranceService, null, null, "unicare/health-insurances");
    }

    @Autowired
    public HealthInsuranceController(
            HealthInsuranceService healthInsuranceService,
            ImageStorageService imageStorageService,
            HealthInsuranceOcrService healthInsuranceOcrService,
            @Value("${app.cloudinary.bhyt-folder:unicare/health-insurances}") String bhytFolder) {
        this.healthInsuranceService = healthInsuranceService;
        this.imageStorageService = imageStorageService;
        this.healthInsuranceOcrService = healthInsuranceOcrService;
        this.bhytFolder = bhytFolder;
    }

    /**
     * Lấy danh sách thẻ BHYT (Nhân viên y tế xem tất cả và lọc; Sinh viên chỉ xem thẻ của chính mình)
     * GET /api/health-insurances?search=...&status=...
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('NHAN_VIEN_Y_TE', 'SINH_VIEN', 'BAN_QUAN_LY')")
    public ResponseEntity<ApiResponse<List<HealthInsuranceResponse>>> getHealthInsurances(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            Principal principal
    ) {
        String currentUsername = principal != null ? principal.getName() : null;
        List<HealthInsuranceResponse> list = healthInsuranceService.getHealthInsurances(search, status, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách thẻ BHYT thành công", list));
    }

    /**
     * Xem chi tiết 1 thẻ BHYT theo ID
     * GET /api/health-insurances/{id}
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('NHAN_VIEN_Y_TE', 'SINH_VIEN', 'BAN_QUAN_LY')")
    public ResponseEntity<ApiResponse<HealthInsuranceResponse>> getHealthInsuranceById(
            @PathVariable Long id,
            Principal principal
    ) {
        String currentUsername = principal != null ? principal.getName() : null;
        HealthInsuranceResponse response = healthInsuranceService.getHealthInsuranceById(id, currentUsername);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Xem thông tin thẻ BHYT của sinh viên theo ID sinh viên
     * GET /api/health-insurances/student/{studentId}
     */
    @GetMapping("/student/{studentId}")
    @PreAuthorize("hasAnyRole('NHAN_VIEN_Y_TE', 'SINH_VIEN', 'BAN_QUAN_LY')")
    public ResponseEntity<ApiResponse<HealthInsuranceResponse>> getHealthInsuranceByStudentId(
            @PathVariable Long studentId,
            Principal principal
    ) {
        String currentUsername = principal != null ? principal.getName() : null;
        HealthInsuranceResponse response = healthInsuranceService.getHealthInsuranceByStudentId(studentId, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin thẻ BHYT sinh viên thành công", response));
    }

    /**
     * Tải ảnh thẻ BHYT lên Cloudinary để lưu trữ và hiển thị lại.
     * POST /api/health-insurances/card-image
     */
    @PostMapping(value = "/card-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('NHAN_VIEN_Y_TE', 'SINH_VIEN')")
    public ResponseEntity<ApiResponse<UploadedImageResponse>> uploadCardImage(
            @RequestParam("file") MultipartFile file
    ) {
        UploadedImageResponse uploaded = imageStorageService.uploadImage(file, bhytFolder);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Tải ảnh thẻ BHYT lên thành công", uploaded));
    }

    /**
     * Đọc thông tin thẻ BHYT từ hình ảnh bằng AI (dự phòng khi quét QR phía Frontend thất bại).
     * POST /api/health-insurances/extract-from-image
     */
    @PostMapping(value = "/extract-from-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('NHAN_VIEN_Y_TE', 'SINH_VIEN')")
    public ResponseEntity<ApiResponse<HealthInsuranceExtractionResponse>> extractFromImage(
            @RequestParam("file") MultipartFile file
    ) {
        HealthInsuranceExtractionResponse extracted = healthInsuranceOcrService.extractFromImage(file);
        return ResponseEntity.ok(ApiResponse.success("Trích xuất thông tin thẻ BHYT từ ảnh thành công", extracted));
    }

    /**
     * Thêm mới thẻ BHYT cho sinh viên
     * POST /api/health-insurances
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('NHAN_VIEN_Y_TE', 'SINH_VIEN')")
    public ResponseEntity<ApiResponse<HealthInsuranceResponse>> createHealthInsurance(
            @Valid @RequestBody HealthInsuranceRequest request,
            Principal principal
    ) {
        String currentUsername = principal != null ? principal.getName() : null;
        HealthInsuranceResponse response = healthInsuranceService.createHealthInsurance(request, currentUsername);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Thêm thẻ BHYT thành công", response));
    }

    /**
     * Cập nhật thông tin thẻ BHYT
     * PUT /api/health-insurances/{id}
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('NHAN_VIEN_Y_TE', 'SINH_VIEN')")
    public ResponseEntity<ApiResponse<HealthInsuranceResponse>> updateHealthInsurance(
            @PathVariable Long id,
            @Valid @RequestBody HealthInsuranceRequest request,
            Principal principal
    ) {
        String currentUsername = principal != null ? principal.getName() : null;
        HealthInsuranceResponse response = healthInsuranceService.updateHealthInsurance(id, request, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Cập nhật thẻ BHYT thành công", response));
    }

    /**
     * Xóa thẻ BHYT
     * DELETE /api/health-insurances/{id}
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('NHAN_VIEN_Y_TE')")
    public ResponseEntity<ApiResponse<Void>> deleteHealthInsurance(
            @PathVariable Long id,
            Principal principal
    ) {
        String currentUsername = principal != null ? principal.getName() : null;
        healthInsuranceService.deleteHealthInsurance(id, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Xóa thẻ BHYT thành công", null));
    }
}

