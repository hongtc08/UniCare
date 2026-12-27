package com.unicare.application.dto.response;

import com.unicare.domain.entity.AcademicClass;
import com.unicare.domain.entity.Appointment;
import com.unicare.domain.entity.MedicalCheckup;
import com.unicare.domain.entity.MedicalStaff;
import com.unicare.domain.entity.Shift;
import com.unicare.domain.entity.Student;
import com.unicare.domain.enums.ServiceType;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

/**
 * Chi tiết Phiếu tư vấn tâm lý kèm Hồ sơ đề xuất khám chuyên sâu (nếu có).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MedicalCheckupDetailResponse {

    private Long id;
    private String checkupCode;
    private String checkupType;
    private String checkupTypeLabel;
    private String timelineCategory;

    private String symptoms;
    private String diagnosisNotes;
    private String treatmentSuggestions;
    private String priorityLevel;
    private String schoolSupportSuggestion;
    private Boolean ctsvVerified;
    private OffsetDateTime ctsvVerifiedAt;
    private String ctsvNote;

    private String status;
    private OffsetDateTime createdAt;
    private OffsetDateTime completedAt;

    // Thời hạn chỉnh sửa phiếu khám theo ca tư vấn
    private OffsetDateTime editDeadline;
    private Boolean editLockedByTime;
    private Integer editGraceMinutes;

    // Sinh viên
    private Long studentId;
    private String studentCode;
    private String studentName;
    private String studentEmail;
    private String studentPhone;
    private String className;
    private String facultyName;

    // Chuyên gia tâm lý
    private Long staffId;
    private String staffCode;
    private String doctorName;
    private String doctorTitle;
    private String doctorSpecialty;

    // Lịch hẹn / Ca tư vấn
    private Long appointmentId;
    private String appointmentCode;
    private LocalDate shiftDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String room;
    private ServiceType shiftType;

    // Phiếu đề xuất khám chuyên sâu (null nếu không có)
    private TransferRecordResponse transferRecord;

    public static MedicalCheckupDetailResponse fromEntity(MedicalCheckup entity) {
        if (entity == null) {
            return null;
        }

        Student student = entity.getStudent();
        MedicalStaff staff = entity.getStaff();
        AcademicClass academicClass = (student != null) ? student.getAcademicClass() : null;
        Appointment appointment = entity.getAppointment();
        Shift shift = (appointment != null) ? appointment.getShift() : null;

        return MedicalCheckupDetailResponse.builder()
                .id(entity.getId())
                .checkupCode(entity.getCheckupCode())
                .checkupType("PSYCHOLOGICAL")
                .checkupTypeLabel("Tư vấn tâm lý")
                .timelineCategory("PSYCHOLOGICAL")
                .symptoms(entity.getSymptoms())
                .diagnosisNotes(entity.getDiagnosisNotes())
                .treatmentSuggestions(entity.getTreatmentSuggestions())
                .priorityLevel(entity.getPriorityLevel())
                .schoolSupportSuggestion(entity.getSchoolSupportSuggestion())
                .ctsvVerified(entity.isCtsvVerified())
                .ctsvVerifiedAt(entity.getCtsvVerifiedAt())
                .ctsvNote(entity.getCtsvNote())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .completedAt(entity.getCompletedAt())
                .studentId(student != null ? student.getId() : null)
                .studentCode(student != null ? student.getStudentCode() : null)
                .studentName(student != null && student.getUser() != null ? student.getUser().getFullName() : null)
                .studentEmail(student != null && student.getUser() != null ? student.getUser().getEmail() : null)
                .studentPhone(student != null && student.getUser() != null ? student.getUser().getPhoneNumber() : null)
                .className(academicClass != null ? academicClass.getClassName() : null)
                .facultyName(academicClass != null && academicClass.getFaculty() != null ? academicClass.getFaculty().getFacultyName() : null)
                .staffId(staff != null ? staff.getId() : null)
                .staffCode(staff != null ? staff.getStaffCode() : null)
                .doctorName(staff != null && staff.getUser() != null ? staff.getUser().getFullName() : null)
                .doctorTitle(staff != null ? staff.getTitle() : null)
                .doctorSpecialty(staff != null ? staff.getSpecialty() : null)
                .appointmentId(appointment != null ? appointment.getId() : null)
                .appointmentCode(appointment != null ? appointment.getAppointmentCode() : null)
                .shiftDate(shift != null ? shift.getShiftDate() : null)
                .startTime(shift != null ? shift.getStartTime() : null)
                .endTime(shift != null ? shift.getEndTime() : null)
                .room(shift != null ? shift.getRoom() : null)
                .shiftType(shift != null ? shift.getShiftType() : null)
                .transferRecord(TransferRecordResponse.fromEntity(entity.getTransferRecord()))
                .build();
    }

    /**
     * Tạo phản hồi cho Sinh viên: khi chưa được Phòng CTSV xác nhận (ctsvVerified == false),
     * ẩn toàn bộ nội dung chuyên môn và chỉ giữ lại metadata cơ bản.
     */
    public static MedicalCheckupDetailResponse fromEntityForStudent(MedicalCheckup entity) {
        if (entity == null) {
            return null;
        }
        if (entity.isCtsvVerified()) {
            return fromEntity(entity);
        }

        MedicalCheckupDetailResponse response = fromEntity(entity);
        response.setSymptoms(null);
        response.setDiagnosisNotes(null);
        response.setTreatmentSuggestions(null);
        response.setPriorityLevel(null);
        response.setSchoolSupportSuggestion(null);
        response.setTransferRecord(null);
        response.setCtsvNote(null);
        response.setCtsvVerified(false);
        response.setCtsvVerifiedAt(null);
        return response;
    }
}
