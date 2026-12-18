package com.unicare.application.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

/**
 * DTO nhận dữ liệu Tiếp nhận sinh viên từ lịch hẹn CONFIRMED
 * và khởi tạo Phiếu tư vấn tâm lý trên bảng medical_checkups (POST /api/medical-records).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class CreateMedicalCheckupRequest {

    @JsonAlias({"appointment_id", "lichHenId"})
    private Long appointmentId;

    @JsonAlias({"student_id", "sinhVienId"})
    private Long studentId;

    @JsonAlias({"student_code", "maSV", "mssv"})
    private String studentCode;

    @JsonAlias({"checkup_type", "loaiPhieu", "type"})
    private String checkupType;

    @JsonAlias({"trieuChung", "trieu_chung", "reasonSymptoms", "reason_symptoms", "bieuHien", "bieu_hien", "psychologicalSymptoms", "psychological_symptoms", "manifestations"})
    private String symptoms;

    @JsonAlias({"diagnosis_notes", "chanDoan", "chan_doan", "diagnosis", "tomTatTuVan", "tom_tat_tu_van", "counselingSummary", "counseling_summary", "consultationSummary", "consultation_summary"})
    private String diagnosisNotes;

    @JsonAlias({"treatment_suggestions", "deXuatGiaiToa", "de_xuat_giai_toa", "deXuatGiaiTo", "reliefSuggestions", "relief_suggestions", "counselingRecommendations"})
    private String treatmentSuggestions;

    @JsonAlias({"priority_level", "mucDoUuTien"})
    private String priorityLevel;

    @JsonAlias({"school_support_suggestion", "deXuatHoTroCTSV", "deXuatHoTroNhaTruong"})
    private String schoolSupportSuggestion;

    @JsonAlias({"trangThai"})
    private String status;
}
