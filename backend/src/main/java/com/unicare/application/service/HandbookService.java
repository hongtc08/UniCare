package com.unicare.application.service;

import com.unicare.application.dto.request.HandbookRequest;
import com.unicare.application.dto.response.HandbookResponse;

import java.util.List;

/**
 * Service quản lý nghiệp vụ Cẩm nang Sức khỏe Tinh thần (UC-02.B, UC-12.B).
 * Luồng duyệt: Bác sĩ/Chuyên gia tạo bài (PENDING) -> Phòng CTSV duyệt (PUBLISHED) hoặc từ chối (REJECTED).
 */
public interface HandbookService {

    List<HandbookResponse> getPublishedHandbooks(String keyword, String topic);

    HandbookResponse getPublishedHandbookById(Long id);

    List<HandbookResponse> getDoctorHandbooks(String currentUsername, String keyword, String topic, String status);

    HandbookResponse getDoctorHandbookById(Long id, String currentUsername);

    HandbookResponse createDoctorHandbook(HandbookRequest request, String currentUsername);

    HandbookResponse updateDoctorHandbook(Long id, HandbookRequest request, String currentUsername);

    List<HandbookResponse> getAllHandbooksForAdmin(String keyword, String topic, String status);

    HandbookResponse getHandbookByIdForAdmin(Long id);

    HandbookResponse approveHandbook(Long id, String reviewerUsername);

    HandbookResponse rejectHandbook(Long id, String rejectReason, String reviewerUsername);

    HandbookResponse updateHandbookStatus(Long id, String status);

    void deleteHandbook(Long id);
}
