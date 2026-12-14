package com.unicare.presentation.controller;

import com.unicare.application.dto.response.DashboardReportResponse;
import com.unicare.application.service.DashboardReportService;
import com.unicare.common.response.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST Controller phục vụ Dashboard 4 Báo cáo Không Ẩn danh cho Phòng CTSV / Ban quản lý (/api/admin/reports - UC-14).
 */
@RestController
@RequestMapping("/api/admin/reports")
@PreAuthorize("hasRole('BAN_QUAN_LY')")
public class DashboardReportController {

    private final DashboardReportService dashboardReportService;

    public DashboardReportController(DashboardReportService dashboardReportService) {
        this.dashboardReportService = dashboardReportService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<DashboardReportResponse>> getDashboardReport(
            @RequestParam(required = false, defaultValue = "MONTH") String periodType,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) String semester,
            @RequestParam(required = false) Integer facultyId
    ) {
        DashboardReportResponse report = dashboardReportService.getDashboardReport(
                periodType,
                year,
                month,
                semester,
                facultyId
        );
        return ResponseEntity.ok(ApiResponse.success("Tổng hợp báo cáo Dashboard thành công", report));
    }
}
