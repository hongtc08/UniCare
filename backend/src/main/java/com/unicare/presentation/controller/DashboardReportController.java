package com.unicare.presentation.controller;

import com.unicare.application.dto.response.DashboardReportResponse;
import com.unicare.application.dto.response.Dass21HighRiskStudentResponse;
import com.unicare.application.dto.response.ExportedReportFile;
import com.unicare.application.service.DashboardReportService;
import com.unicare.application.service.ReportExportService;
import com.unicare.common.response.ApiResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * REST Controller phục vụ Dashboard 4 Báo cáo Không Ẩn danh & Xuất Excel/PDF
 * cho Phòng CTSV (/api/admin/reports - UC-14, UC-15).
 */
@RestController
@RequestMapping("/api/admin/reports")
@PreAuthorize("hasRole('BAN_QUAN_LY')")
public class DashboardReportController {

        private final DashboardReportService dashboardReportService;
        private final ReportExportService reportExportService;

        public DashboardReportController(DashboardReportService dashboardReportService) {
                this(dashboardReportService, null);
        }

        @Autowired
        public DashboardReportController(
                        DashboardReportService dashboardReportService,
                        ReportExportService reportExportService) {
                this.dashboardReportService = dashboardReportService;
                this.reportExportService = reportExportService;
        }

        @GetMapping("/dashboard")
        public ResponseEntity<ApiResponse<DashboardReportResponse>> getDashboardReport(
                        @RequestParam(required = false, defaultValue = "MONTH") String periodType,
                        @RequestParam(required = false) Integer year,
                        @RequestParam(required = false) Integer month,
                        @RequestParam(required = false) String semester,
                        @RequestParam(required = false) Integer facultyId) {
                DashboardReportResponse report = dashboardReportService.getDashboardReport(
                                periodType,
                                year,
                                month,
                                semester,
                                facultyId);
                return ResponseEntity.ok(ApiResponse.success("Tổng hợp báo cáo Dashboard thành công", report));
        }

        /**
         * Danh sách định danh sinh viên có kết quả DASS-21 mức Nặng / Rất nặng
         * kèm trạng thái phân tích AI và lịch hẹn tư vấn.
         * GET /api/admin/reports/dass21-high-risk?periodType=...&year=...&month=...&semester=...&facultyId=...
         */
        @GetMapping("/dass21-high-risk")
        public ResponseEntity<ApiResponse<List<Dass21HighRiskStudentResponse>>> getHighRiskDass21Students(
                        @RequestParam(required = false, defaultValue = "MONTH") String periodType,
                        @RequestParam(required = false) Integer year,
                        @RequestParam(required = false) Integer month,
                        @RequestParam(required = false) String semester,
                        @RequestParam(required = false) Integer facultyId) {
                List<Dass21HighRiskStudentResponse> students = dashboardReportService.getHighRiskDass21Students(
                                periodType,
                                year,
                                month,
                                semester,
                                facultyId);
                return ResponseEntity.ok(ApiResponse.success(
                                "Lấy danh sách sinh viên nguy cơ cao DASS-21 thành công", students));
        }

        /**
         * Xuất 4 nhóm báo cáo tổng hợp sang tệp Excel/PDF
         * GET/api/admin/reports/export?format=excel|pdf&periodType=...&year=...&month=...&semester=...&facultyId=...
         */
        @GetMapping("/export")
        public ResponseEntity<byte[]> exportDashboardReport(
                        @RequestParam(required = false) String format,
                        @RequestParam(required = false, defaultValue = "MONTH") String periodType,
                        @RequestParam(required = false) Integer year,
                        @RequestParam(required = false) Integer month,
                        @RequestParam(required = false) String semester,
                        @RequestParam(required = false) Integer facultyId) {
                ExportedReportFile exported = reportExportService.exportDashboardReport(
                                format,
                                periodType,
                                year,
                                month,
                                semester,
                                facultyId);

                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.parseMediaType(exported.getContentType()));
                headers.setContentDisposition(
                                ContentDisposition.attachment()
                                                .filename(exported.getFilename(), StandardCharsets.UTF_8)
                                                .build());
                return ResponseEntity.ok().headers(headers).body(exported.getContent());
        }
}
