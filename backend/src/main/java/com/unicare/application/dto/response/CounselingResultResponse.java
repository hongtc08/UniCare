package com.unicare.application.dto.response;

import com.unicare.domain.entity.AcademicClass;
import com.unicare.domain.entity.Appointment;
import com.unicare.domain.entity.MedicalCheckup;
import com.unicare.domain.entity.MedicalStaff;
import com.unicare.domain.entity.Shift;
import com.unicare.domain.entity.Student;
import com.unicare.domain.entity.TransferRecord;
import com.unicare.domain.entity.User;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

/**
 * DTO kết quả buổi tư vấn tâm lý dành cho Phòng CTSV xem chi tiết, theo dõi
 * phiếu đề xuất khám chuyên sâu (nếu có) và xác nhận tiếp nhận (verify).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CounselingResultResponse {

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TransferRecordSummary {
        private Long id;
        private String recordCode;
        private String targetHospital;
        private String transferReason;
        private String currentCondition;
        private OffsetDateTime transferredAt;
    }

    private Long id;
    private String checkupCode;
    private String status;
    private OffsetDateTime completedAt;

    // Thông tin lịch hẹn
    private Long appointmentId;
    private String appointmentCode;
    private LocalDate shiftDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String room;

    // Thông tin sinh viên (hành chính)
    private Long studentId;
    private String studentCode;
    private String studentName;
    private String className;
    private String facultyName;

    // Chuyên gia tâm lý phụ trách
    private Long staffId;
    private String doctorName;

    // Ghi nhận kết quả buổi tư vấn từ bác sĩ / chuyên gia tâm lý
    private String symptoms;
    private String diagnosisNotes;
    private String treatmentSuggestions;

    // Tóm tắt điều phối & hỗ trợ CTSV
    private String priorityLevel;
    private String schoolSupportSuggestion;

    // Phiếu đề xuất khám chuyên sâu (nếu có)
    private boolean hasTransferRecord;
    private TransferRecordSummary transferRecord;

    // Trạng thái CTSV tiếp nhận (verify)
    private boolean ctsvVerified;
    private OffsetDateTime ctsvVerifiedAt;
    private Long ctsvVerifiedById;
    private String ctsvVerifiedByName;
    private String ctsvNote;

    public static CounselingResultResponse fromEntity(MedicalCheckup entity) {
        if (entity == null) {
            return null;
        }

        Student student = entity.getStudent();
        User studentUser = student != null ? student.getUser() : null;
        AcademicClass academicClass = student != null ? student.getAcademicClass() : null;
        MedicalStaff staff = entity.getStaff();
        User staffUser = staff != null ? staff.getUser() : null;
        Appointment appointment = entity.getAppointment();
        Shift shift = appointment != null ? appointment.getShift() : null;
        User verifiedBy = entity.getCtsvVerifiedBy();
        TransferRecord transfer = entity.getTransferRecord();
        TransferRecordSummary transferSummary = transfer != null
                ? TransferRecordSummary.builder()
                        .id(transfer.getId())
                        .recordCode(transfer.getRecordCode())
                        .targetHospital(transfer.getTargetHospital())
                        .transferReason(transfer.getTransferReason())
                        .currentCondition(transfer.getCurrentCondition())
                        .transferredAt(transfer.getTransferredAt())
                        .build()
                : null;

        return CounselingResultResponse.builder()
                .id(entity.getId())
                .checkupCode(entity.getCheckupCode())
                .status(entity.getStatus())
                .completedAt(entity.getCompletedAt())
                .appointmentId(appointment != null ? appointment.getId() : null)
                .appointmentCode(appointment != null ? appointment.getAppointmentCode() : null)
                .shiftDate(shift != null ? shift.getShiftDate() : null)
                .startTime(shift != null ? shift.getStartTime() : null)
                .endTime(shift != null ? shift.getEndTime() : null)
                .room(shift != null ? shift.getRoom() : null)
                .studentId(student != null ? student.getId() : null)
                .studentCode(student != null ? student.getStudentCode() : null)
                .studentName(studentUser != null ? studentUser.getFullName() : null)
                .className(academicClass != null ? academicClass.getClassName() : null)
                .facultyName(academicClass != null && academicClass.getFaculty() != null
                        ? academicClass.getFaculty().getFacultyName()
                        : null)
                .staffId(staff != null ? staff.getId() : null)
                .doctorName(staffUser != null ? staffUser.getFullName() : null)
                .symptoms(entity.getSymptoms())
                .diagnosisNotes(entity.getDiagnosisNotes())
                .treatmentSuggestions(entity.getTreatmentSuggestions())
                .priorityLevel(entity.getPriorityLevel())
                .schoolSupportSuggestion(entity.getSchoolSupportSuggestion())
                .hasTransferRecord(transferSummary != null)
                .transferRecord(transferSummary)
                .ctsvVerified(entity.isCtsvVerified())
                .ctsvVerifiedAt(entity.getCtsvVerifiedAt())
                .ctsvVerifiedById(verifiedBy != null ? verifiedBy.getId() : null)
                .ctsvVerifiedByName(verifiedBy != null ? verifiedBy.getFullName() : null)
                .ctsvNote(entity.getCtsvNote())
                .build();
    }
}
