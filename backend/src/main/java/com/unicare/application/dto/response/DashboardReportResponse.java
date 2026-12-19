package com.unicare.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO tổng hợp Dashboard 4 nhóm Báo cáo Không Ẩn danh dành cho Phòng CTSV (GET /api/admin/reports/dashboard - UC-14).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardReportResponse {

    private FilterInfo filter;
    private SummaryKpis summaryKpis;
    private Dass21Distribution dass21Distribution;
    private SpecialistReferrals specialistReferrals;
    private AppointmentPerformance appointmentPerformance;
    private HealthInsuranceStats healthInsuranceStats;
    private List<Dass21HighRiskStudentResponse> highRiskStudents;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FilterInfo {
        private String periodType;
        private Integer year;
        private Integer month;
        private Integer semester;
        private Integer facultyId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SummaryKpis {
        private long totalStudents;
        private long totalDass21Tests;
        private long highRiskStudentCount;
        private long totalAppointments;
        private long completedAppointments;
        private double noShowRate;
        private long totalSpecialistReferrals;
        private double insuranceCoverageRate;
        private long expiringOrExpiredInsuranceCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Dass21Distribution {
        private List<LevelBucket> depression;
        private List<LevelBucket> anxiety;
        private List<LevelBucket> stress;
        private List<FacultyDass21Summary> byFaculty;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LevelBucket {
        private String level;
        private long count;
        private double percent;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FacultyDass21Summary {
        private Integer facultyId;
        private String facultyName;
        private long normal;
        private long mild;
        private long moderate;
        private long severe;
        private long extremelySevere;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SpecialistReferrals {
        private long totalCount;
        private List<FacultyCountItem> byFaculty;
        private List<MonthCountItem> byMonth;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FacultyCountItem {
        private Integer facultyId;
        private String facultyName;
        private long count;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonthCountItem {
        private String label;
        private long count;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AppointmentPerformance {
        private long total;
        private long confirmed;
        private long completed;
        private long canceled;
        private long noShow;
        private double completedRate;
        private double canceledRate;
        private double noShowRate;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HealthInsuranceStats {
        private long declaredCount;
        private long undeclaredCount;
        private long activeCount;
        private long expiringSoonCount;
        private long expiredCount;
        private List<FacultyInsuranceSummary> byFaculty;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FacultyInsuranceSummary {
        private Integer facultyId;
        private String facultyName;
        private long totalStudents;
        private long declaredCount;
        private long expiringSoonCount;
        private long expiredCount;
    }
}
