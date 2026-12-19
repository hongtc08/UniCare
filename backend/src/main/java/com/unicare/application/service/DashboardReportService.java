package com.unicare.application.service;

import com.unicare.application.dto.response.DashboardReportResponse;
import com.unicare.application.dto.response.Dass21HighRiskStudentResponse;

import java.util.List;

/**
 * Service tổng hợp Dashboard 4 nhóm Báo cáo Không Ẩn danh dành cho Phòng CTSV (UC-14).
 * Được tái sử dụng trực tiếp bởi API Xuất Báo cáo Excel/PDF (UC-15) để đảm bảo số liệu khớp 100%.
 */
public interface DashboardReportService {

    DashboardReportResponse getDashboardReport(
            String periodType,
            Integer year,
            Integer month,
            String semester,
            Integer facultyId
    );

    List<Dass21HighRiskStudentResponse> getHighRiskDass21Students(
            String periodType,
            Integer year,
            Integer month,
            String semester,
            Integer facultyId
    );
}
