package com.unicare.application.service;

import com.unicare.application.dto.request.SubmitDass21Request;
import com.unicare.application.dto.response.Dass21HistoryResponse;
import com.unicare.application.dto.response.Dass21QuestionnaireResponse;
import com.unicare.application.dto.response.Dass21ResultResponse;

import java.time.LocalDate;

/**
 * Interface nghiệp vụ cho Bài trắc nghiệm Tâm lý DASS-21 của Sinh viên.
 */
public interface Dass21Service {

    /**
     * Lấy bộ 21 câu hỏi chuẩn DASS-21 kèm thang điểm lựa chọn 0-3 và hướng dẫn làm bài.
     */
    Dass21QuestionnaireResponse getQuestionnaire(String currentUsername);

    /**
     * Nộp bài DASS-21 (21 câu trả lời điểm 0-3), tự động tính điểm 3 nhóm nhân hệ số 2,
     * phân loại 5 mức độ, lưu vào bảng dass21_results và trả kèm gợi ý hành động.
     */
    Dass21ResultResponse submitAssessment(SubmitDass21Request request, String currentUsername);

    /**
     * Lấy lịch sử kết quả DASS-21 của chính sinh viên đang đăng nhập (kèm chuỗi điểm xu hướng).
     */
    Dass21HistoryResponse getMyHistory(
            String currentUsername,
            Long requestedStudentId,
            LocalDate fromDate,
            LocalDate toDate
    );

    /**
     * Lấy chi tiết một lần làm bài DASS-21 theo mã ID (chỉ chính sinh viên sở hữu mới được xem).
     */
    Dass21ResultResponse getMyResultById(Long id, String currentUsername);

    /**
     * Chạy lại phân tích AI cho kết quả DASS-21 theo ID (cập nhật bản ghi 1-1 hiện có).
     */
    Dass21ResultResponse reanalyzeResult(Long id, String currentUsername);
}
