package com.unicare.application.service;

import com.unicare.application.dto.response.Dass21AiAnalysisResponse;

/**
 * Dịch vụ phân tích tự động kết quả DASS-21 bằng LLM (ẩn danh PII) kèm Fallback.
 */
public interface AiAnalysisService {

    /**
     * Phân tích kết quả DASS-21 theo ID (kèm lịch sử test gần nhất và nhật ký tâm trạng đã ẩn danh PII),
     * lưu 1-1 vào bảng dass21_ai_analyses (hoặc cập nhật nếu đã tồn tại) và trả về DTO kết quả.
     * Lưu ý: Không bọc transaction ngoài lời gọi HTTP tới LLM.
     */
    Dass21AiAnalysisResponse analyzeAndSave(Long dass21ResultId);
}
