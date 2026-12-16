package com.unicare.application.service;

import com.unicare.application.dto.response.ExportedReportFile;

/**
 * Service xuất 4 nhóm Báo cáo Tổng hợp Dashboard ra tệp Excel/PDF
 */
public interface ReportExportService {

    ExportedReportFile exportDashboardReport(
            String format,
            String periodType,
            Integer year,
            Integer month,
            String semester,
            Integer facultyId);
}
