package com.unicare.presentation.controller;

import com.unicare.application.dto.request.VerifyCounselingResultRequest;
import com.unicare.application.dto.response.CounselingResultResponse;
import com.unicare.application.service.CounselingResultService;
import com.unicare.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;

/**
 * REST Controller cho Phòng CTSV / Ban quản lý tiếp nhận và xác nhận (verify)
 * kết quả buổi tư vấn tâm lý (/api/admin/counseling-results).
 */
@RestController
@RequestMapping("/api/admin/counseling-results")
@PreAuthorize("hasRole('BAN_QUAN_LY')")
public class AdminCounselingResultController {

    private final CounselingResultService counselingResultService;

    public AdminCounselingResultController(CounselingResultService counselingResultService) {
        this.counselingResultService = counselingResultService;
    }

    /**
     * Lấy danh sách kết quả buổi tư vấn tâm lý đã hoàn tất (ẩn thông tin bệnh án nhạy cảm).
     * GET /api/admin/counseling-results?verified=false&priorityLevel=HIGH
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<CounselingResultResponse>>> getCompletedCounselingResults(
            @RequestParam(required = false) Boolean verified,
            @RequestParam(required = false) String priorityLevel,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        List<CounselingResultResponse> results = counselingResultService.getCompletedCounselingResults(
                currentUsername, verified, priorityLevel);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách kết quả tư vấn cho Phòng CTSV thành công", results));
    }

    /**
     * Phòng CTSV xác nhận đã tiếp nhận kết quả buổi tư vấn tâm lý.
     * PATCH /api/admin/counseling-results/{id}/verify
     */
    @PatchMapping("/{id:\\d+}/verify")
    public ResponseEntity<ApiResponse<CounselingResultResponse>> verifyCounselingResult(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) VerifyCounselingResultRequest request,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        CounselingResultResponse verified = counselingResultService.verifyCounselingResult(id, request, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Xác nhận đã tiếp nhận kết quả tư vấn thành công", verified));
    }
}
