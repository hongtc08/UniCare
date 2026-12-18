package com.unicare.application.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

/**
 * DTO nhận dữ liệu cập nhật nội dung chuyên môn và quản lý trạng thái Phiếu tư vấn tâm lý
 * (DRAFT: Lưu nháp cho phép sửa tiếp; COMPLETED: Hoàn tất buổi tư vấn và khóa Read-only vĩnh viễn)
 * trên bảng medical_checkups (PUT /api/medical-records/{id}).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class UpdateMedicalCheckupRequest {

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
