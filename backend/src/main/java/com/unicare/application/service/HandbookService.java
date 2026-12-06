package com.unicare.application.service;

import com.unicare.application.dto.request.HandbookRequest;
import com.unicare.application.dto.response.HandbookResponse;

import java.util.List;

/**
 * Service quản lý nghiệp vụ Cẩm nang Sức khỏe Tinh thần (UC-02.B, UC-12.B).
 */
public interface HandbookService {

    List<HandbookResponse> getPublishedHandbooks(String keyword, String topic);

    HandbookResponse getPublishedHandbookById(Long id);

    List<HandbookResponse> getAllHandbooksForAdmin(String keyword, String topic, String status);

    HandbookResponse getHandbookByIdForAdmin(Long id);

    HandbookResponse createHandbook(HandbookRequest request, String currentUsername);

    HandbookResponse updateHandbook(Long id, HandbookRequest request, String currentUsername);

    HandbookResponse updateHandbookStatus(Long id, String status);

    void deleteHandbook(Long id);
}
