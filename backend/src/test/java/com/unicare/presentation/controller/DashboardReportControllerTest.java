package com.unicare.presentation.controller;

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
import com.unicare.application.dto.response.Dass21HighRiskStudentResponse;
import com.unicare.application.dto.response.ExportedReportFile;
import com.unicare.application.service.DashboardReportService;
import com.unicare.application.service.ReportExportService;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.presentation.advice.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("MockMvc Test: DashboardReportController (GET /api/admin/reports/dashboard)")
class DashboardReportControllerTest {

    private MockMvc mockMvc;

    @Mock
    private DashboardReportService dashboardReportService;

    @Mock
    private ReportExportService reportExportService;

    @InjectMocks
    private DashboardReportController dashboardReportController;

    private DashboardReportResponse sampleReport;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(dashboardReportController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        sampleReport = DashboardReportResponse.builder()
                .filter(FilterInfo.builder()
                        .periodType("MONTH")
                        .year(2026)
                        .month(12)
                        .semester(null)
                        .facultyId(1)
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
                        .depression(List.of(LevelBucket.builder().level("Bình thường").count(180).percent(58.1).build()))
                        .anxiety(List.of(LevelBucket.builder().level("Bình thường").count(160).percent(51.6).build()))
                        .stress(List.of(LevelBucket.builder().level("Bình thường").count(170).percent(54.8).build()))
                        .byFaculty(List.of(FacultyDass21Summary.builder()
                                .facultyId(1).facultyName("CNTT").normal(50).mild(20).moderate(15).severe(10).extremelySevere(5).build()))
                        .build())
                .specialistReferrals(SpecialistReferrals.builder()
                        .totalCount(19)
                        .byFaculty(List.of(FacultyCountItem.builder().facultyId(1).facultyName("CNTT").count(8).build()))
                        .byMonth(List.of(MonthCountItem.builder().label("12/2026").count(12).build()))
                        .build())
                .appointmentPerformance(AppointmentPerformance.builder()
                        .total(180).confirmed(15).completed(135).canceled(15).noShow(15)
                        .completedRate(75.0).canceledRate(8.3).noShowRate(8.3).build())
                .healthInsuranceStats(HealthInsuranceStats.builder()
                        .declaredCount(424).undeclaredCount(26).activeCount(390).expiringSoonCount(22).expiredCount(12)
                        .byFaculty(List.of(FacultyInsuranceSummary.builder()
                                .facultyId(1).facultyName("CNTT").totalStudents(150).declaredCount(144).expiringSoonCount(8).expiredCount(4).build()))
                        .build())
                .build();
    }

    @Test
    @DisplayName("Kiểm tra annotation @PreAuthorize chỉ cho phép BAN_QUAN_LY trên DashboardReportController")
    void controllerRequiresManagerRole() {
        PreAuthorize annotation = DashboardReportController.class.getAnnotation(PreAuthorize.class);
        assertThat(annotation).isNotNull();
        assertThat(annotation.value()).isEqualTo("hasRole('BAN_QUAN_LY')");
    }

    @Test
    @DisplayName("GET /api/admin/reports/dashboard - Trả về đầy đủ 4 nhóm báo cáo theo bộ lọc MONTH và SEMESTER")
    void getDashboardReport_Success() throws Exception {
        when(dashboardReportService.getDashboardReport("MONTH", 2026, 12, null, 1))
                .thenReturn(sampleReport);

        mockMvc.perform(get("/api/admin/reports/dashboard")
                        .param("periodType", "MONTH")
                        .param("year", "2026")
                        .param("month", "12")
                        .param("facultyId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.filter.periodType").value("MONTH"))
                .andExpect(jsonPath("$.data.summaryKpis.totalStudents").value(450))
                .andExpect(jsonPath("$.data.summaryKpis.noShowRate").value(8.3))
                .andExpect(jsonPath("$.data.summaryKpis.insuranceCoverageRate").value(94.2))
                .andExpect(jsonPath("$.data.dass21Distribution.depression[0].level").value("Bình thường"))
                .andExpect(jsonPath("$.data.dass21Distribution.byFaculty[0].facultyName").value("CNTT"))
                .andExpect(jsonPath("$.data.specialistReferrals.totalCount").value(19))
                .andExpect(jsonPath("$.data.specialistReferrals.byMonth[0].label").value("12/2026"))
                .andExpect(jsonPath("$.data.appointmentPerformance.noShow").value(15))
                .andExpect(jsonPath("$.data.healthInsuranceStats.declaredCount").value(424));

        // Kiểm tra mặc định periodType = MONTH khi không truyền query params
        when(dashboardReportService.getDashboardReport("MONTH", null, null, null, null))
                .thenReturn(sampleReport);

        mockMvc.perform(get("/api/admin/reports/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("GET /api/admin/reports/dashboard - Trả về 400 Bad Request khi tham số kỳ sai và 404 khi không tìm thấy Khoa")
    void getDashboardReport_BadRequestAndNotFound() throws Exception {
        when(dashboardReportService.getDashboardReport("INVALID", 2026, null, null, null))
                .thenThrow(new BadRequestException("Loại kỳ báo cáo không hợp lệ"));

        mockMvc.perform(get("/api/admin/reports/dashboard")
                        .param("periodType", "INVALID")
                        .param("year", "2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        when(dashboardReportService.getDashboardReport("SEMESTER", 2026, null, "1", 999))
                .thenThrow(new ResourceNotFoundException("Không tìm thấy Khoa với mã ID: 999"));

        mockMvc.perform(get("/api/admin/reports/dashboard")
                        .param("periodType", "SEMESTER")
                        .param("year", "2026")
                        .param("semester", "1")
                        .param("facultyId", "999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("GET /api/admin/reports/export - Xuất file Excel (.xlsx) và PDF (.pdf) kèm header tải xuống")
    void exportDashboardReport_ExcelAndPdf_Success() throws Exception {
        byte[] excelBytes = new byte[]{0x50, 0x4B, 0x03, 0x04};
        when(reportExportService.exportDashboardReport("excel", "MONTH", 2026, 12, null, 1))
                .thenReturn(ExportedReportFile.builder()
                        .content(excelBytes)
                        .filename("UniCare_BaoCao_Thang_12_2026_Khoa_1.xlsx")
                        .contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                        .build());

        mockMvc.perform(get("/api/admin/reports/export")
                        .param("format", "excel")
                        .param("periodType", "MONTH")
                        .param("year", "2026")
                        .param("month", "12")
                        .param("facultyId", "1"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("UniCare_BaoCao_Thang_12_2026_Khoa_1.xlsx")))
                .andExpect(content().bytes(excelBytes));

        byte[] pdfBytes = "%PDF-1.5".getBytes();
        when(reportExportService.exportDashboardReport("pdf", "SEMESTER", 2026, null, "1", null))
                .thenReturn(ExportedReportFile.builder()
                        .content(pdfBytes)
                        .filename("UniCare_BaoCao_HK1_2026.pdf")
                        .contentType("application/pdf")
                        .build());

        mockMvc.perform(get("/api/admin/reports/export")
                        .param("format", "pdf")
                        .param("periodType", "SEMESTER")
                        .param("year", "2026")
                        .param("semester", "1"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("UniCare_BaoCao_HK1_2026.pdf")))
                .andExpect(content().bytes(pdfBytes));
    }

    @Test
    @DisplayName("GET /api/admin/reports/export - Trả về 400 Bad Request khi định dạng xuất không hợp lệ")
    void exportDashboardReport_InvalidFormat_ReturnsBadRequest() throws Exception {
        when(reportExportService.exportDashboardReport("csv", "MONTH", null, null, null, null))
                .thenThrow(new BadRequestException("Định dạng xuất báo cáo không hợp lệ (chỉ chấp nhận excel hoặc pdf)."));

        mockMvc.perform(get("/api/admin/reports/export")
                        .param("format", "csv"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("GET /api/admin/reports/dass21-high-risk - Trả danh sách SV nguy cơ cao kèm trạng thái AI & lịch hẹn")
    void getHighRiskDass21Students_Success() throws Exception {
        Dass21HighRiskStudentResponse studentItem = Dass21HighRiskStudentResponse.builder()
                .studentId(101L)
                .studentCode("24520001")
                .studentName("Nguyễn Văn A")
                .className("SE100.O11")
                .facultyName("CNTT")
                .latestResultId(202L)
                .depressionScore(24)
                .depressionLevel("Nặng")
                .highestSeverity("Nặng")
                .highestSeverityCode("SEVERE")
                .aiAnalyzed(true)
                .aiRecommendationLevel("URGENT")
                .hasAppointment(true)
                .latestAppointmentStatus("CONFIRMED")
                .latestAppointmentCode("LH002")
                .build();

        when(dashboardReportService.getHighRiskDass21Students("SEMESTER", 2026, null, "1", 1))
                .thenReturn(List.of(studentItem));

        mockMvc.perform(get("/api/admin/reports/dass21-high-risk")
                        .param("periodType", "SEMESTER")
                        .param("year", "2026")
                        .param("semester", "1")
                        .param("facultyId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].studentCode").value("24520001"))
                .andExpect(jsonPath("$.data[0].highestSeverityCode").value("SEVERE"))
                .andExpect(jsonPath("$.data[0].aiAnalyzed").value(true))
                .andExpect(jsonPath("$.data[0].latestAppointmentStatus").value("CONFIRMED"));

        when(dashboardReportService.getHighRiskDass21Students("MONTH", null, null, null, null))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/admin/reports/dass21-high-risk"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isEmpty());
    }
}
