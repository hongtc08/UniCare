package com.unicare.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * DTO danh sách định danh sinh viên nguy cơ cao DASS-21 (mức Nặng / Rất nặng)
 * kèm trạng thái phân tích AI và lịch hẹn tư vấn dành cho Phòng CTSV.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Dass21HighRiskStudentResponse {

    // Định danh sinh viên (khớp Dass21RiskReportCard trên FE)
    private Long studentId;
    private String studentCode;
    private String studentName;
    private String className;
    private String facultyName;

    // Kết quả DASS-21 nguy cơ cao gần nhất trong kỳ lọc
    private Long latestResultId;
    private OffsetDateTime testDate;
    private Integer depressionScore;
    private String depressionLevel;
    private Integer anxietyScore;
    private String anxietyLevel;
    private Integer stressScore;
    private String stressLevel;
    private String highestSeverity;
    private String highestSeverityCode;

    // Trạng thái phân tích AI
    private boolean aiAnalyzed;
    private String aiRecommendationLevel;
    private Boolean aiFallback;
    private OffsetDateTime aiAnalyzedAt;

    // Trạng thái lịch hẹn tư vấn
    private boolean hasAppointment;
    private String latestAppointmentStatus;
    private String latestAppointmentCode;
    private LocalDate latestAppointmentDate;
}
