/**
 * DTO trả về thông tin tóm tắt của mỗi lần tư vấn tâm lý trước đó trong hồ sơ sức khỏe tổng hợp của sinh viên.
 */
package com.unicare.application.dto.response;

import com.unicare.domain.entity.Appointment;
import com.unicare.domain.entity.MedicalCheckup;
import com.unicare.domain.entity.MedicalStaff;

import java.time.OffsetDateTime;

public class MedicalCheckupSummaryResponse {

    private Long id;
    private String checkupCode;
    private String checkupType;
    private String timelineCategory;
    private String symptoms;
    private String diagnosisNotes;
    private String treatmentSuggestions;
    private String priorityLevel;
    private String schoolSupportSuggestion;
    private Long staffId;
    private String staffCode;
    private String doctorName;
    private String doctorTitle;
    private String doctorSpecialty;
    private Long appointmentId;
    private String appointmentCode;
    private String status;
    private OffsetDateTime createdAt;
    private OffsetDateTime completedAt;

    public MedicalCheckupSummaryResponse() {
    }

    public static MedicalCheckupSummaryResponse fromEntity(MedicalCheckup entity) {
        if (entity == null) {
            return null;
        }
        MedicalCheckupSummaryResponse response = new MedicalCheckupSummaryResponse();
        response.setId(entity.getId());
        response.setCheckupCode(entity.getCheckupCode());
        response.setCheckupType("PSYCHOLOGICAL");
        response.setTimelineCategory("PSYCHOLOGICAL");
        response.setSymptoms(entity.getSymptoms());
        response.setDiagnosisNotes(entity.getDiagnosisNotes());
        response.setTreatmentSuggestions(entity.getTreatmentSuggestions());
        response.setPriorityLevel(entity.getPriorityLevel());
        response.setSchoolSupportSuggestion(entity.getSchoolSupportSuggestion());
        response.setStatus(entity.getStatus());
        response.setCreatedAt(entity.getCreatedAt());
        response.setCompletedAt(entity.getCompletedAt());

        MedicalStaff staff = entity.getStaff();
        if (staff != null) {
            response.setStaffId(staff.getId());
            response.setStaffCode(staff.getStaffCode());
            response.setDoctorTitle(staff.getTitle());
            response.setDoctorSpecialty(staff.getSpecialty());
            if (staff.getUser() != null) {
                response.setDoctorName(staff.getUser().getFullName());
            }
        }

        Appointment appointment = entity.getAppointment();
        if (appointment != null) {
            response.setAppointmentId(appointment.getId());
            response.setAppointmentCode(appointment.getAppointmentCode());
        }

        return response;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCheckupCode() {
        return checkupCode;
    }

    public void setCheckupCode(String checkupCode) {
        this.checkupCode = checkupCode;
    }

    public String getCheckupType() {
        return checkupType;
    }

    public void setCheckupType(String checkupType) {
        this.checkupType = checkupType;
    }

    public String getTimelineCategory() {
        return timelineCategory;
    }

    public void setTimelineCategory(String timelineCategory) {
        this.timelineCategory = timelineCategory;
    }

    public String getSymptoms() {
        return symptoms;
    }

    public void setSymptoms(String symptoms) {
        this.symptoms = symptoms;
    }

    public String getDiagnosisNotes() {
        return diagnosisNotes;
    }

    public void setDiagnosisNotes(String diagnosisNotes) {
        this.diagnosisNotes = diagnosisNotes;
    }

    public String getTreatmentSuggestions() {
        return treatmentSuggestions;
    }

    public void setTreatmentSuggestions(String treatmentSuggestions) {
        this.treatmentSuggestions = treatmentSuggestions;
    }

    public String getPriorityLevel() {
        return priorityLevel;
    }

    public void setPriorityLevel(String priorityLevel) {
        this.priorityLevel = priorityLevel;
    }

    public String getSchoolSupportSuggestion() {
        return schoolSupportSuggestion;
    }

    public void setSchoolSupportSuggestion(String schoolSupportSuggestion) {
        this.schoolSupportSuggestion = schoolSupportSuggestion;
    }

    public Long getStaffId() {
        return staffId;
    }

    public void setStaffId(Long staffId) {
        this.staffId = staffId;
    }

    public String getStaffCode() {
        return staffCode;
    }

    public void setStaffCode(String staffCode) {
        this.staffCode = staffCode;
    }

    public String getDoctorName() {
        return doctorName;
    }

    public void setDoctorName(String doctorName) {
        this.doctorName = doctorName;
    }

    public String getDoctorTitle() {
        return doctorTitle;
    }

    public void setDoctorTitle(String doctorTitle) {
        this.doctorTitle = doctorTitle;
    }

    public String getDoctorSpecialty() {
        return doctorSpecialty;
    }

    public void setDoctorSpecialty(String doctorSpecialty) {
        this.doctorSpecialty = doctorSpecialty;
    }

    public Long getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(Long appointmentId) {
        this.appointmentId = appointmentId;
    }

    public String getAppointmentCode() {
        return appointmentCode;
    }

    public void setAppointmentCode(String appointmentCode) {
        this.appointmentCode = appointmentCode;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public OffsetDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(OffsetDateTime completedAt) {
        this.completedAt = completedAt;
    }
}
