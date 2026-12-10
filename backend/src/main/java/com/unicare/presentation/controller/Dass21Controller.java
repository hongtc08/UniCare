package com.unicare.presentation.controller;

import com.unicare.application.dto.request.SubmitDass21Request;
import com.unicare.application.dto.response.Dass21HistoryResponse;
import com.unicare.application.dto.response.Dass21QuestionnaireResponse;
import com.unicare.application.dto.response.Dass21ResultResponse;
import com.unicare.application.service.Dass21Service;
import com.unicare.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;

/**
 * REST Controller cung cấp các API Bài trắc nghiệm Tâm lý DASS-21 (/api/mental-health/dass21).
 */
@RestController
@RequestMapping("/api/mental-health/dass21")
public class Dass21Controller {

    private final Dass21Service dass21Service;

    public Dass21Controller(Dass21Service dass21Service) {
        this.dass21Service = dass21Service;
    }

    /**
     * Lấy bộ 21 câu hỏi chuẩn DASS-21 kèm thang lựa chọn 0-3.
     * GET /api/mental-health/dass21 (hoặc /api/mental-health/dass21/questions)
     */
    @GetMapping({"", "/questions"})
    @PreAuthorize("hasAnyRole('SINH_VIEN', 'NHAN_VIEN_Y_TE', 'BAN_QUAN_LY')")
    public ResponseEntity<ApiResponse<Dass21QuestionnaireResponse>> getQuestionnaire(Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        Dass21QuestionnaireResponse response = dass21Service.getQuestionnaire(currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Lấy bộ câu hỏi DASS-21 thành công", response));
    }

    /**
     * Nộp bài trắc nghiệm DASS-21 (21 câu trả lời điểm 0-3), tự động tính điểm 3 nhóm (x2),
     * phân loại 5 mức độ, lưu vào bảng dass21_results và trả kèm gợi ý hành động.
     * POST /api/mental-health/dass21
     */
    @PostMapping
    @PreAuthorize("hasRole('SINH_VIEN')")
    public ResponseEntity<ApiResponse<Dass21ResultResponse>> submitAssessment(
            @Valid @RequestBody SubmitDass21Request request,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        Dass21ResultResponse response = dass21Service.submitAssessment(request, currentUsername);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Hoàn thành bài đánh giá DASS-21 thành công", response));
    }

    /**
     * Lấy lịch sử kết quả DASS-21 (Sinh viên xem của chính mình; Chuyên gia / Phòng CTSV truyền studentId để xem Read-only).
     * GET /api/mental-health/dass21/history (hoặc /results, /my-results)
     */
    @GetMapping({"/history", "/results", "/my-results"})
    @PreAuthorize("hasAnyRole('SINH_VIEN', 'NHAN_VIEN_Y_TE', 'BAN_QUAN_LY')")
    public ResponseEntity<ApiResponse<Dass21HistoryResponse>> getMyHistory(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(name = "studentId", required = false) Long studentId,
            @RequestParam(name = "student_id", required = false) Long studentIdSnake,
            Principal principal) {
        if (studentId != null && studentIdSnake != null && !studentId.equals(studentIdSnake)) {
            throw new AccessDeniedException("Sinh viên chỉ được phép xem kết quả DASS-21 của chính mình");
        }
        Long effectiveStudentId = studentId != null ? studentId : studentIdSnake;
        String currentUsername = principal != null ? principal.getName() : null;
        Dass21HistoryResponse response = dass21Service.getMyHistory(
                currentUsername,
                effectiveStudentId,
                fromDate,
                toDate
        );
        return ResponseEntity.ok(ApiResponse.success("Lấy lịch sử đánh giá DASS-21 thành công", response));
    }

    /**
     * Lấy lịch sử kết quả DASS-21 của một sinh viên theo ID (Read-only cho Chuyên gia tâm lý & Phòng CTSV).
     * GET /api/mental-health/dass21/students/{studentId}
     */
    @GetMapping("/students/{studentId:\\d+}")
    @PreAuthorize("hasAnyRole('NHAN_VIEN_Y_TE', 'BAN_QUAN_LY')")
    public ResponseEntity<ApiResponse<Dass21HistoryResponse>> getStudentHistory(
            @PathVariable Long studentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        Dass21HistoryResponse response = dass21Service.getMyHistory(
                currentUsername,
                studentId,
                fromDate,
                toDate
        );
        return ResponseEntity.ok(ApiResponse.success("Lấy lịch sử đánh giá DASS-21 của sinh viên thành công", response));
    }

    /**
     * Lấy chi tiết một kết quả DASS-21 theo mã ID (Sinh viên xem của mình; Chuyên gia / Phòng CTSV xem Read-only).
     * GET /api/mental-health/dass21/{id} (hoặc /results/{id})
     */
    @GetMapping({"/{id:\\d+}", "/results/{id:\\d+}"})
    @PreAuthorize("hasAnyRole('SINH_VIEN', 'NHAN_VIEN_Y_TE', 'BAN_QUAN_LY')")
    public ResponseEntity<ApiResponse<Dass21ResultResponse>> getMyResultById(
            @PathVariable Long id,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        Dass21ResultResponse response = dass21Service.getMyResultById(id, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Lấy chi tiết kết quả DASS-21 thành công", response));
    }

    /**
     * Phân tích lại bằng AI cho kết quả DASS-21 (cập nhật bản ghi dass21_ai_analyses 1-1).
     * POST /api/mental-health/dass21/{id}/reanalyze
     */
    @PostMapping("/{id:\\d+}/reanalyze")
    @PreAuthorize("hasRole('SINH_VIEN')")
    public ResponseEntity<ApiResponse<Dass21ResultResponse>> reanalyzeResult(
            @PathVariable Long id,
            Principal principal) {
        String currentUsername = principal != null ? principal.getName() : null;
        Dass21ResultResponse response = dass21Service.reanalyzeResult(id, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Phân tích lại kết quả DASS-21 bằng AI thành công", response));
    }
}
