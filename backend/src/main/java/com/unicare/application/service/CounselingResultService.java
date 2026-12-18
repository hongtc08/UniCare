package com.unicare.application.service;

import com.unicare.application.dto.request.VerifyCounselingResultRequest;
import com.unicare.application.dto.response.CounselingResultResponse;

import java.util.List;

/**
 * Nghiệp vụ tiếp nhận và xác nhận (verify) kết quả buổi tư vấn tâm lý dành cho Phòng CTSV.
 */
public interface CounselingResultService {

    /**
     * Lấy danh sách kết quả tư vấn đã hoàn tất để Phòng CTSV theo dõi và tiếp nhận.
     */
    List<CounselingResultResponse> getCompletedCounselingResults(
            String currentUsername,
            Boolean verified,
            String priorityLevel
    );

    /**
     * Phòng CTSV xác nhận đã tiếp nhận kết quả buổi tư vấn.
     */
    CounselingResultResponse verifyCounselingResult(
            Long checkupId,
            VerifyCounselingResultRequest request,
            String currentUsername
    );
}
