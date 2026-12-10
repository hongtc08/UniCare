package com.unicare.presentation.controller;

import com.unicare.application.dto.request.CreateMedicalCheckupRequest;
import com.unicare.application.dto.request.CreateTransferRecordRequest;
import com.unicare.application.dto.request.UpdateMedicalCheckupRequest;
import com.unicare.application.dto.response.MedicalCheckupDetailResponse;
import com.unicare.application.dto.response.TransferReferralPrintResponse;
import com.unicare.application.service.MedicalCheckupService;
import com.unicare.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

/**
 * REST Controller cung cấp các API Tiếp nhận lịch hẹn tư vấn tâm lý, Lập Phiếu tư vấn tâm lý Read-only,
 * Tra cứu chi tiết Phiếu tư vấn và Lập Phiếu đề xuất khám chuyên sâu (/api/medical-records).
 */
@RestController
@RequestMapping("/api/medical-records")
public class MedicalCheckupController {

    private final MedicalCheckupService medicalCheckupService;

    public MedicalCheckupController(MedicalCheckupService medicalCheckupService) {
        this.medicalCheckupService = medicalCheckupService;
    }

    /**
     * Tiếp nhận sinh viên từ lịch hẹn CONFIRMED và lập Phiếu tư vấn tâm lý trên bảng medical_checkups.
     * POST /api/medical-records
     */
    @PostMapping
    @PreAuthorize("hasRole('NHAN_VIEN_Y_TE')")
    public ResponseEntity<ApiResponse<MedicalCheckupDetailResponse>> createCheckup(
            @Valid @RequestBody CreateMedicalCheckupRequest request,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        MedicalCheckupDetailResponse response = medicalCheckupService.createCheckup(request, currentUsername);
        String message = "COMPLETED".equalsIgnoreCase(response.getStatus())
                ? "Tiếp nhận và hoàn tất phiếu tư vấn tâm lý thành công"
                : "Tiếp nhận sinh viên và tạo phiếu tư vấn tâm lý thành công";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(message, response));
    }

    /**
     * Cập nhật nội dung chuyên môn của Phiếu tư vấn tâm lý (biểu hiện tâm lý, tóm tắt buổi tư vấn, đề xuất giải tỏa)
     * và quản lý trạng thái DRAFT (lưu nháp) / COMPLETED (hoàn tất buổi tư vấn, khóa cứng Read-only vĩnh viễn).
     * PUT /api/medical-records/{id}
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('NHAN_VIEN_Y_TE')")
    public ResponseEntity<ApiResponse<MedicalCheckupDetailResponse>> updateCheckup(
            @PathVariable Long id,
            @Valid @RequestBody UpdateMedicalCheckupRequest request,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        MedicalCheckupDetailResponse response = medicalCheckupService.updateCheckup(id, request, currentUsername);
        String message = "COMPLETED".equalsIgnoreCase(response.getStatus())
                ? "Hoàn tất buổi tư vấn và khóa phiếu tư vấn tâm lý thành công"
                : "Lưu nháp phiếu tư vấn tâm lý thành công";
        return ResponseEntity.ok(ApiResponse.success(message, response));
    }

    /**
     * Hoàn tất buổi tư vấn trực tiếp: chuyển trạng thái sang COMPLETED, đổi lịch hẹn sang COMPLETED,
     * ghi nhận completed_at và khóa cứng Read-only vĩnh viễn.
     * PUT /api/medical-records/{id}/complete
     */
    @PutMapping("/{id}/complete")
    @PreAuthorize("hasRole('NHAN_VIEN_Y_TE')")
    public ResponseEntity<ApiResponse<MedicalCheckupDetailResponse>> completeCheckup(
            @PathVariable Long id,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        MedicalCheckupDetailResponse response = medicalCheckupService.completeCheckup(id, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Hoàn tất buổi tư vấn và khóa phiếu tư vấn tâm lý thành công", response));
    }

    /**
     * Xóa phiếu tư vấn tâm lý đang ở trạng thái nháp (DRAFT).
     * Chặn cứng vĩnh viễn mọi thao tác xóa nếu phiếu đã ở trạng thái COMPLETED.
     * DELETE /api/medical-records/{id}
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('NHAN_VIEN_Y_TE')")
    public ResponseEntity<ApiResponse<Void>> deleteCheckup(
            @PathVariable Long id,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        medicalCheckupService.deleteCheckup(id, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Xóa phiếu tư vấn tâm lý nháp thành công", null));
    }

    /**
     * Lấy thông tin Phiếu tư vấn tâm lý theo mã lịch hẹn (appointmentId).
     * GET /api/medical-records/by-appointment/{appointmentId}
     */
    @GetMapping("/by-appointment/{appointmentId}")
    @PreAuthorize("hasAnyRole('SINH_VIEN', 'NHAN_VIEN_Y_TE', 'BAN_QUAN_LY')")
    public ResponseEntity<ApiResponse<MedicalCheckupDetailResponse>> getCheckupByAppointment(
            @PathVariable Long appointmentId,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        MedicalCheckupDetailResponse response = medicalCheckupService.getCheckupByAppointment(appointmentId, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin phiếu tư vấn tâm lý theo lịch hẹn thành công", response));
    }

    /**
     * Lấy chi tiết Phiếu tư vấn tâm lý theo ID.
     * GET /api/medical-records/{id}
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SINH_VIEN', 'NHAN_VIEN_Y_TE', 'BAN_QUAN_LY')")
    public ResponseEntity<ApiResponse<MedicalCheckupDetailResponse>> getCheckupDetail(
            @PathVariable Long id,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        MedicalCheckupDetailResponse response = medicalCheckupService.getCheckupDetail(id, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin chi tiết phiếu tư vấn tâm lý thành công", response));
    }

    /**
     * Lập Phiếu đề xuất khám chuyên sâu trên bảng transfer_records:
     * Lưu cơ sở chuyên khoa tâm lý/tâm thần gợi ý, lý do đề xuất, tình trạng hiện tại;
     * khóa chỉ đọc và tự động kết thúc buổi tư vấn tại trường.
     * POST /api/medical-records/{id}/transfer
     */
    @PostMapping("/{id}/transfer")
    @PreAuthorize("hasRole('NHAN_VIEN_Y_TE')")
    public ResponseEntity<ApiResponse<MedicalCheckupDetailResponse>> createTransferRecord(
            @PathVariable Long id,
            @Valid @RequestBody CreateTransferRecordRequest request,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        MedicalCheckupDetailResponse response = medicalCheckupService.createTransferRecord(id, request, currentUsername);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Lập phiếu đề xuất khám chuyên sâu và hoàn tất buổi tư vấn thành công", response));
    }

    /**
     * Kết xuất dữ liệu chuẩn / bản in để xuất Phiếu đề xuất khám chuyên sâu.
     * GET /api/medical-records/{id}/transfer (và /transfer/print, /transfer/referral-paper)
     */
    @GetMapping({"/{id}/transfer", "/{id}/transfer/print", "/{id}/transfer/referral-paper"})
    @PreAuthorize("hasAnyRole('SINH_VIEN', 'NHAN_VIEN_Y_TE', 'BAN_QUAN_LY')")
    public ResponseEntity<ApiResponse<TransferReferralPrintResponse>> getTransferReferralPaper(
            @PathVariable Long id,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        TransferReferralPrintResponse response = medicalCheckupService.getTransferReferralPaper(id, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Lấy dữ liệu phiếu đề xuất khám chuyên sâu thành công", response));
    }
}
