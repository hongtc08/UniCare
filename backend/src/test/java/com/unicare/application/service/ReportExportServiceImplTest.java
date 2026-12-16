package com.unicare.application.service;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.unicare.application.dto.response.DashboardReportResponse;
import com.unicare.application.dto.response.DashboardReportResponse.AppointmentPerformance;
import com.unicare.application.dto.response.DashboardReportResponse.Dass21Distribution;
import com.unicare.application.dto.response.DashboardReportResponse.FacultyCountItem;
import com.unicare.application.dto.response.DashboardReportResponse.FacultyDass21Summary;
import com.unicare.application.dto.response.DashboardReportResponse.FacultyInsuranceSummary;
import com.unicare.application.dto.response.DashboardReportResponse.FilterInfo;
import com.unicare.application.dto.response.DashboardReportResponse.HealthInsuranceStats;
import com.unicare.application.dto.response.DashboardReportResponse.LevelBucket;
import com.unicare.application.dto.response.DashboardReportResponse.MonthCountItem;
import com.unicare.application.dto.response.DashboardReportResponse.SpecialistReferrals;
import com.unicare.application.dto.response.DashboardReportResponse.SummaryKpis;
import com.unicare.application.dto.response.ExportedReportFile;
import com.unicare.application.service.impl.ReportExportServiceImpl;
import com.unicare.common.exception.BadRequestException;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Test: ReportExportServiceImpl (Xuất Excel/PDF 4 nhóm báo cáo - UC-15)")
class ReportExportServiceImplTest {

    @Mock
    private DashboardReportService dashboardReportService;

    private ReportExportServiceImpl reportExportService;
    private DashboardReportResponse sampleReport;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-16T06:00:00Z"), ReportDateRangeHelper.VIETNAM_ZONE);
        reportExportService = new ReportExportServiceImpl(dashboardReportService, fixedClock);

        sampleReport = DashboardReportResponse.builder()
                .filter(FilterInfo.builder()
                        .periodType("MONTH")
                        .year(2026)
                        .month(12)
                        .semester(null)
                        .facultyId(null)
                        .build())
                .summaryKpis(SummaryKpis.builder()
                        .totalStudents(450)
                        .totalDass21Tests(310)
                        .highRiskStudentCount(28)
                        .totalAppointments(180)
                        .completedAppointments(135)
                        .noShowRate(8.3)
                        .totalSpecialistReferrals(19)
                        .insuranceCoverageRate(94.2)
                        .expiringOrExpiredInsuranceCount(34)
                        .build())
                .dass21Distribution(Dass21Distribution.builder()
                        .depression(List.of(
                                LevelBucket.builder().level("Bình thường").count(180).percent(58.1).build(),
                                LevelBucket.builder().level("Nặng").count(20).percent(6.5).build()
                        ))
                        .anxiety(List.of(LevelBucket.builder().level("Bình thường").count(160).percent(51.6).build()))
                        .stress(List.of(LevelBucket.builder().level("Vừa").count(70).percent(22.6).build()))
                        .byFaculty(List.of(FacultyDass21Summary.builder()
                                .facultyId(1).facultyName("Công nghệ Phần mềm")
                                .normal(50).mild(20).moderate(15).severe(10).extremelySevere(5).build()))
                        .build())
                .specialistReferrals(SpecialistReferrals.builder()
                        .totalCount(19)
                        .byFaculty(List.of(FacultyCountItem.builder()
                                .facultyId(1).facultyName("Công nghệ Phần mềm").count(8).build()))
                        .byMonth(List.of(MonthCountItem.builder().label("12/2026").count(19).build()))
                        .build())
                .appointmentPerformance(AppointmentPerformance.builder()
                        .total(180).confirmed(15).completed(135).canceled(15).noShow(15)
                        .completedRate(75.0).canceledRate(8.3).noShowRate(8.3).build())
                .healthInsuranceStats(HealthInsuranceStats.builder()
                        .declaredCount(424).undeclaredCount(26).activeCount(390)
                        .expiringSoonCount(22).expiredCount(12)
                        .byFaculty(List.of(FacultyInsuranceSummary.builder()
                                .facultyId(1).facultyName("Công nghệ Phần mềm")
                                .totalStudents(150).declaredCount(144).expiringSoonCount(8).expiredCount(4).build()))
                        .build())
                .build();
    }

    @Test
    @DisplayName("Xuất Excel (.xlsx) theo Tháng: sinh đủ 5 sheet chuẩn tên và đúng số liệu Dashboard")
    void exportExcel_Month_GeneratesAllFiveSheets() throws Exception {
        when(dashboardReportService.getDashboardReport("MONTH", 2026, 12, null, null))
                .thenReturn(sampleReport);

        ExportedReportFile exported = reportExportService.exportDashboardReport(
                "excel", "MONTH", 2026, 12, null, null);

        assertThat(exported.getFilename()).isEqualTo("UniCare_BaoCao_Thang_12_2026.xlsx");
        assertThat(exported.getContentType()).isEqualTo(ReportExportServiceImpl.CONTENT_TYPE_EXCEL);
        assertThat(exported.getContent()).isNotEmpty();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(exported.getContent()))) {
            assertThat(workbook.getNumberOfSheets()).isEqualTo(5);
            assertThat(workbook.getSheetName(0)).isEqualTo("Tong_Quan");
            assertThat(workbook.getSheetName(1)).isEqualTo("1_Rui_Ro_DASS21");
            assertThat(workbook.getSheetName(2)).isEqualTo("2_De_Xuat_Kham_Sau");
            assertThat(workbook.getSheetName(3)).isEqualTo("3_Hieu_Suat_Lich_Hen");
            assertThat(workbook.getSheetName(4)).isEqualTo("4_Tinh_Trang_BHYT");

            Sheet overview = workbook.getSheet("Tong_Quan");
            assertThat(overview.getRow(6).getCell(1).getNumericCellValue()).isEqualTo(450d);
            assertThat(overview.getRow(11).getCell(1).getStringCellValue()).isEqualTo("8.3%");

            Sheet dassSheet = workbook.getSheet("1_Rui_Ro_DASS21");
            assertThat(dassSheet.getRow(2).getCell(0).getStringCellValue()).isEqualTo("Trầm cảm");
            assertThat(dassSheet.getRow(2).getCell(1).getStringCellValue()).isEqualTo("Bình thường");
            assertThat(dassSheet.getRow(2).getCell(2).getNumericCellValue()).isEqualTo(180d);

            Sheet referralSheet = workbook.getSheet("2_De_Xuat_Kham_Sau");
            assertThat(referralSheet.getRow(1).getCell(1).getNumericCellValue()).isEqualTo(19d);

            Sheet apptSheet = workbook.getSheet("3_Hieu_Suat_Lich_Hen");
            assertThat(apptSheet.getRow(6).getCell(1).getNumericCellValue()).isEqualTo(15d);
            assertThat(apptSheet.getRow(6).getCell(2).getStringCellValue()).isEqualTo("8.3%");

            Sheet bhytSheet = workbook.getSheet("4_Tinh_Trang_BHYT");
            assertThat(bhytSheet.getRow(2).getCell(1).getNumericCellValue()).isEqualTo(424d);
        }

        verify(dashboardReportService).getDashboardReport("MONTH", 2026, 12, null, null);
    }

    @Test
    @DisplayName("Xuất PDF (.pdf) theo Học kỳ và Khoa: giữ nguyên tiếng Việt Unicode và đặt tên tệp đúng")
    void exportPdf_SemesterAndFaculty_GeneratesReadableVietnamesePdf() throws Exception {
        sampleReport.setFilter(FilterInfo.builder()
                .periodType("SEMESTER")
                .year(2026)
                .month(null)
                .semester(1)
                .facultyId(1)
                .build());
        when(dashboardReportService.getDashboardReport("SEMESTER", 2026, null, "1", 1))
                .thenReturn(sampleReport);

        ExportedReportFile exported = reportExportService.exportDashboardReport(
                "PDF", "SEMESTER", 2026, null, "1", 1);

        assertThat(exported.getFilename()).isEqualTo("UniCare_BaoCao_HK1_2026_Khoa_1.pdf");
        assertThat(exported.getContentType()).isEqualTo(ReportExportServiceImpl.CONTENT_TYPE_PDF);
        assertThat(new String(exported.getContent(), 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        try (PdfReader reader = new PdfReader(exported.getContent())) {
            assertThat(reader.getNumberOfPages()).isGreaterThanOrEqualTo(1);
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder fullText = new StringBuilder();
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                fullText.append(extractor.getTextFromPage(page)).append('\n');
            }
            assertThat(fullText.toString())
                    .contains("BÁO CÁO TỔNG HỢP SỨC KHỎE TINH THẦN")
                    .contains("Học kỳ 1")
                    .contains("Công nghệ Phần mềm");
        }
    }

    @Test
    @DisplayName("Xuất báo cáo khi dữ liệu rỗng / null: không phát sinh lỗi cho cả Excel và PDF")
    void exportReports_EmptyData_HandledGracefully() throws Exception {
        DashboardReportResponse emptyReport = DashboardReportResponse.builder()
                .filter(FilterInfo.builder().periodType("MONTH").year(2026).month(12).build())
                .summaryKpis(SummaryKpis.builder().build())
                .dass21Distribution(Dass21Distribution.builder().build())
                .specialistReferrals(SpecialistReferrals.builder().build())
                .appointmentPerformance(AppointmentPerformance.builder().build())
                .healthInsuranceStats(HealthInsuranceStats.builder().build())
                .build();

        when(dashboardReportService.getDashboardReport("MONTH", 2026, 12, null, null))
                .thenReturn(emptyReport);

        ExportedReportFile excel = reportExportService.exportDashboardReport(
                "xlsx", "MONTH", 2026, 12, null, null);
        ExportedReportFile pdf = reportExportService.exportDashboardReport(
                "pdf", "MONTH", 2026, 12, null, null);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(excel.getContent()));
             PdfReader reader = new PdfReader(pdf.getContent())) {
            assertThat(wb.getNumberOfSheets()).isEqualTo(5);
            assertThat(reader.getNumberOfPages()).isGreaterThanOrEqualTo(1);
        }
    }

    @Test
    @DisplayName("Từ chối định dạng xuất không hợp lệ hoặc để trống (400 Bad Request)")
    void exportReport_InvalidFormat_ThrowsBadRequest() {
        assertThatThrownBy(() -> reportExportService.exportDashboardReport(null, "MONTH", 2026, 12, null, null))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> reportExportService.exportDashboardReport("   ", "MONTH", 2026, 12, null, null))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> reportExportService.exportDashboardReport("csv", "MONTH", 2026, 12, null, null))
                .isInstanceOf(BadRequestException.class);

        verifyNoInteractions(dashboardReportService);
    }
}
