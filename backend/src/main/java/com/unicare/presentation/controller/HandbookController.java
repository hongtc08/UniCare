package com.unicare.presentation.controller;

import com.unicare.application.dto.response.HandbookResponse;
import com.unicare.application.service.HandbookService;
import com.unicare.common.response.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST Controller cung cấp API đọc Cẩm nang Sức khỏe Tinh thần cho cả 3 vai trò (/api/handbooks).
 */
@RestController
@RequestMapping("/api/handbooks")
@PreAuthorize("isAuthenticated()")
public class HandbookController {

    private final HandbookService handbookService;

    public HandbookController(HandbookService handbookService) {
        this.handbookService = handbookService;
    }

    /**
     * Lấy danh sách bài viết cẩm nang sức khỏe tinh thần đang xuất bản (PUBLISHED).
     * GET /api/handbooks?keyword=...&topic=...
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<HandbookResponse>>> getPublishedHandbooks(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String topic) {
        List<HandbookResponse> handbooks = handbookService.getPublishedHandbooks(keyword, topic);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách cẩm nang sức khỏe tinh thần thành công", handbooks));
    }

    /**
     * Xem chi tiết một bài viết cẩm nang đang xuất bản (PUBLISHED).
     * GET /api/handbooks/{id}
     */
    @GetMapping("/{id:\\d+}")
    public ResponseEntity<ApiResponse<HandbookResponse>> getPublishedHandbookById(@PathVariable Long id) {
        HandbookResponse handbook = handbookService.getPublishedHandbookById(id);
        return ResponseEntity.ok(ApiResponse.success("Lấy chi tiết bài viết cẩm nang thành công", handbook));
    }
}
