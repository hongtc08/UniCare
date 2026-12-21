package com.unicare.application.service;

import com.unicare.application.dto.request.VerifyCounselingResultRequest;
import com.unicare.application.dto.response.CounselingResultResponse;
import com.unicare.application.service.impl.CounselingResultServiceImpl;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.AcademicClass;
import com.unicare.domain.entity.Appointment;
import com.unicare.domain.entity.Faculty;
import com.unicare.domain.entity.MedicalCheckup;
import com.unicare.domain.entity.MedicalStaff;
import com.unicare.domain.entity.Shift;
import com.unicare.domain.entity.Student;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.UserStatus;
import com.unicare.domain.repository.MedicalCheckupRepository;
import com.unicare.domain.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CounselingResultServiceImplTest {

    @Mock
    private MedicalCheckupRepository medicalCheckupRepository;

    @Mock
    private UserRepository userRepository;

    private CounselingResultServiceImpl service;
    private Clock fixedClock;

    private User managerUser;
    private User studentAccount;
    private MedicalCheckup unverifiedHigh;
    private MedicalCheckup verifiedLow;
    private MedicalCheckup draftCheckup;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(
                Instant.parse("2026-12-18T11:30:00Z"),
                CounselingResultServiceImpl.VIETNAM_ZONE
        );
        service = new CounselingResultServiceImpl(medicalCheckupRepository, userRepository, fixedClock);

        managerUser = User.builder()
                .id(1L)
                .username("ctsv01")
                .fullName("Phòng CTSV")
                .role(Role.BAN_QUAN_LY)
                .status(UserStatus.ACTIVE)
                .build();

        studentAccount = User.builder()
                .id(10L)
                .username("24520579")
                .fullName("Tăng Chấn Hồng")
                .role(Role.SINH_VIEN)
                .status(UserStatus.ACTIVE)
                .build();

        Faculty faculty = Faculty.builder().id(1).facultyCode("CNPM").facultyName("Công nghệ Phần mềm").build();
        AcademicClass academicClass = AcademicClass.builder()
                .id(1).classCode("SE100.O11").className("SE100.O11").academicYear("K19").faculty(faculty).build();
        Student student = Student.builder()
                .id(10L).user(studentAccount).studentCode("24520579").academicClass(academicClass).build();

        User doctorUser = User.builder().id(20L).fullName("ThS. Nguyễn Tâm Lý").role(Role.NHAN_VIEN_Y_TE).build();
        MedicalStaff doctor = MedicalStaff.builder().id(20L).user(doctorUser).staffCode("CG01").build();

        Shift shift = Shift.builder()
                .id(5L).staff(doctor).shiftDate(LocalDate.of(2026, 12, 18))
                .startTime(LocalTime.of(9, 0)).endTime(LocalTime.of(9, 30)).room("P.102").build();
        Appointment appointment = Appointment.builder()
                .id(50L).appointmentCode("LH26120050").student(student).shift(shift).status("COMPLETED").build();

        unverifiedHigh = MedicalCheckup.builder()
                .id(101L)
                .checkupCode("PK26120101")
                .student(student)
                .staff(doctor)
                .appointment(appointment)
                .symptoms("Triệu chứng lâm sàng bí mật")
                .diagnosisNotes("Chẩn đoán lâm sàng bí mật")
                .treatmentSuggestions("Ngủ đủ giấc")
                .priorityLevel("HIGH")
                .schoolSupportSuggestion("Hỗ trợ dời lịch thi")
                .status("COMPLETED")
                .completedAt(OffsetDateTime.now(fixedClock).minusHours(1))
                .build();

        verifiedLow = MedicalCheckup.builder()
                .id(102L)
                .checkupCode("PK26120102")
                .student(student)
                .staff(doctor)
                .appointment(appointment)
                .priorityLevel("LOW")
                .schoolSupportSuggestion("Không có")
                .ctsvVerifiedAt(OffsetDateTime.now(fixedClock).minusMinutes(30))
                .ctsvVerifiedBy(managerUser)
                .ctsvNote("Đã ghi nhận")
                .status("COMPLETED")
                .completedAt(OffsetDateTime.now(fixedClock).minusHours(2))
                .build();

        draftCheckup = MedicalCheckup.builder()
                .id(103L)
                .checkupCode("PK26120103")
                .student(student)
                .staff(doctor)
                .appointment(appointment)
                .status("DRAFT")
                .build();
    }

    @Test
    @DisplayName("GET counseling-results: Lọc theo verified và priorityLevel đúng, không lộ triệu chứng/chẩn đoán")
    void getCompletedCounselingResults_FiltersAndMasksClinicalDetails() {
        when(userRepository.findByUsername("ctsv01")).thenReturn(Optional.of(managerUser));
        when(medicalCheckupRepository.searchCompletedForCtsvWithDetails(false, "HIGH"))
                .thenReturn(List.of(unverifiedHigh));
        when(medicalCheckupRepository.searchCompletedForCtsvWithDetails(true, ""))
                .thenReturn(List.of(verifiedLow));

        List<CounselingResultResponse> unverifiedList =
                service.getCompletedCounselingResults("ctsv01", false, "high");

        assertThat(unverifiedList).hasSize(1);
        CounselingResultResponse item = unverifiedList.get(0);
        assertThat(item.getId()).isEqualTo(101L);
        assertThat(item.getStudentCode()).isEqualTo("24520579");
        assertThat(item.getFacultyName()).isEqualTo("Công nghệ Phần mềm");
        assertThat(item.getPriorityLevel()).isEqualTo("HIGH");
        assertThat(item.getSchoolSupportSuggestion()).isEqualTo("Hỗ trợ dời lịch thi");
        assertThat(item.isCtsvVerified()).isFalse();

        List<CounselingResultResponse> verifiedList =
                service.getCompletedCounselingResults("ctsv01", true, "ALL");
        assertThat(verifiedList).hasSize(1);
        assertThat(verifiedList.get(0).isCtsvVerified()).isTrue();
        assertThat(verifiedList.get(0).getCtsvVerifiedByName()).isEqualTo("Phòng CTSV");
    }

    @Test
    @DisplayName("PATCH verify: Xác nhận tiếp nhận thành công, ghi nhận người xác nhận, thời gian và ghi chú")
    void verifyCounselingResult_Success() {
        when(userRepository.findByUsername("ctsv01")).thenReturn(Optional.of(managerUser));
        when(medicalCheckupRepository.findByIdForCtsvWithDetails(101L)).thenReturn(Optional.of(unverifiedHigh));
        when(medicalCheckupRepository.save(any(MedicalCheckup.class))).thenAnswer(inv -> inv.getArgument(0));

        VerifyCounselingResultRequest req = VerifyCounselingResultRequest.builder()
                .ctsvNote("  Đã chuyển cố vấn học tập hỗ trợ  ")
                .build();

        CounselingResultResponse res = service.verifyCounselingResult(101L, req, "ctsv01");

        assertThat(res.isCtsvVerified()).isTrue();
        assertThat(res.getCtsvVerifiedAt()).isEqualTo(OffsetDateTime.now(fixedClock));
        assertThat(res.getCtsvVerifiedById()).isEqualTo(1L);
        assertThat(res.getCtsvVerifiedByName()).isEqualTo("Phòng CTSV");
        assertThat(res.getCtsvNote()).isEqualTo("Đã chuyển cố vấn học tập hỗ trợ");
    }

    @Test
    @DisplayName("Chặn sai quyền, priority sai định dạng, phiếu chưa hoàn tất hoặc đã verify trước đó")
    void validationAndAuthorizationChecks() {
        assertThatThrownBy(() -> service.getCompletedCounselingResults(null, null, null))
                .isInstanceOf(AccessDeniedException.class);

        when(userRepository.findByUsername("24520579")).thenReturn(Optional.of(studentAccount));
        assertThatThrownBy(() -> service.getCompletedCounselingResults("24520579", null, null))
                .isInstanceOf(AccessDeniedException.class);

        when(userRepository.findByUsername("ctsv01")).thenReturn(Optional.of(managerUser));
        assertThatThrownBy(() -> service.getCompletedCounselingResults("ctsv01", null, "INVALID"))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> service.verifyCounselingResult(0L, null, "ctsv01"))
                .isInstanceOf(BadRequestException.class);

        when(medicalCheckupRepository.findByIdForCtsvWithDetails(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.verifyCounselingResult(999L, null, "ctsv01"))
                .isInstanceOf(ResourceNotFoundException.class);

        when(medicalCheckupRepository.findByIdForCtsvWithDetails(103L)).thenReturn(Optional.of(draftCheckup));
        assertThatThrownBy(() -> service.verifyCounselingResult(103L, null, "ctsv01"))
                .isInstanceOf(BadRequestException.class);

        when(medicalCheckupRepository.findByIdForCtsvWithDetails(102L)).thenReturn(Optional.of(verifiedLow));
        assertThatThrownBy(() -> service.verifyCounselingResult(102L, null, "ctsv01"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Bao phủ các nhánh biên constructor, null/blank filters, save fallback, DTO fromEntity và MedicalCheckup entity")
    void fullBranchCoverageForServiceDtoAndEntity() {
        CounselingResultServiceImpl defaultClockSvc = new CounselingResultServiceImpl(medicalCheckupRepository, userRepository);
        CounselingResultServiceImpl nullClockSvc = new CounselingResultServiceImpl(medicalCheckupRepository, userRepository, null);
        assertThat(defaultClockSvc).isNotNull();

        assertThatThrownBy(() -> nullClockSvc.getCompletedCounselingResults("   ", null, null))
                .isInstanceOf(AccessDeniedException.class);

        when(userRepository.findByUsername("unknown")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> nullClockSvc.getCompletedCounselingResults("unknown", null, null))
                .isInstanceOf(ResourceNotFoundException.class);

        when(userRepository.findByUsername("ctsv01")).thenReturn(Optional.of(managerUser));

        when(medicalCheckupRepository.searchCompletedForCtsvWithDetails(null, "")).thenReturn(null);
        assertThat(nullClockSvc.getCompletedCounselingResults("ctsv01", null, null)).isEmpty();

        when(medicalCheckupRepository.searchCompletedForCtsvWithDetails(null, "")).thenReturn(Collections.emptyList());
        assertThat(nullClockSvc.getCompletedCounselingResults("ctsv01", null, "   ")).isEmpty();

        MedicalCheckup noPriorityCompleted = MedicalCheckup.builder()
                .id(104L)
                .checkupCode("PK26120104")
                .priorityLevel(null)
                .status("COMPLETED")
                .build();
        when(medicalCheckupRepository.searchCompletedForCtsvWithDetails(null, "HIGH"))
                .thenReturn(List.of(unverifiedHigh));
        when(medicalCheckupRepository.searchCompletedForCtsvWithDetails(null, ""))
                .thenReturn(List.of(unverifiedHigh, noPriorityCompleted));
        assertThat(nullClockSvc.getCompletedCounselingResults("ctsv01", null, "HIGH")).hasSize(1);
        assertThat(nullClockSvc.getCompletedCounselingResults("ctsv01", null, "ALL")).hasSize(2);

        // verify với checkupId null, request null, blank note, save trả null & verifiedTime null
        assertThatThrownBy(() -> nullClockSvc.verifyCounselingResult(null, null, "ctsv01"))
                .isInstanceOf(BadRequestException.class);

        when(medicalCheckupRepository.findByIdForCtsvWithDetails(104L)).thenReturn(Optional.of(noPriorityCompleted));
        when(medicalCheckupRepository.save(any(MedicalCheckup.class))).thenAnswer(inv -> inv.getArgument(0));
        CounselingResultResponse blankNoteVerified = nullClockSvc.verifyCounselingResult(
                104L, VerifyCounselingResultRequest.builder().ctsvNote("   ").build(), "ctsv01");
        assertThat(blankNoteVerified.isCtsvVerified()).isTrue();
        assertThat(blankNoteVerified.getCtsvNote()).isNull();

        MedicalCheckup nullTimeVerify = MedicalCheckup.builder().id(105L).status("COMPLETED").build();
        nullTimeVerify.markCtsvVerified(managerUser, "OK", null);
        assertThat(nullTimeVerify.getCtsvVerifiedAt()).isNotNull();

        // DTO fromEntity với các nhánh nested null
        assertThat(CounselingResultResponse.fromEntity(null)).isNull();
        MedicalCheckup nestedPartial = MedicalCheckup.builder()
                .id(106L)
                .student(Student.builder().id(1L).user(null)
                        .academicClass(AcademicClass.builder().id(2).className("SE").faculty(null).build())
                        .build())
                .staff(MedicalStaff.builder().id(3L).user(null).build())
                .appointment(Appointment.builder().id(4L).shift(null).build())
                .build();
        CounselingResultResponse partialRes = CounselingResultResponse.fromEntity(nestedPartial);
        assertThat(partialRes.getStudentName()).isNull();
        assertThat(partialRes.getFacultyName()).isNull();
        assertThat(partialRes.getDoctorName()).isNull();
        assertThat(partialRes.getShiftDate()).isNull();

        // MedicalCheckup.prePersist các nhánh mặc định và đã có giá trị
        MedicalCheckup blankPrePersist = new MedicalCheckup();
        blankPrePersist.setStatus("   ");
        blankPrePersist.setCheckupType("   ");
        blankPrePersist.setCreatedAt(null);
        blankPrePersist.prePersist();
        assertThat(blankPrePersist.getStatus()).isEqualTo("DRAFT");
        assertThat(blankPrePersist.getCheckupType()).isEqualTo("PSYCHOLOGICAL");
        assertThat(blankPrePersist.getCreatedAt()).isNotNull();

        OffsetDateTime fixedTime = OffsetDateTime.now(fixedClock);
        MedicalCheckup filledPrePersist = MedicalCheckup.builder()
                .status("COMPLETED")
                .checkupType("PSYCHOLOGICAL")
                .createdAt(fixedTime)
                .build();
        filledPrePersist.prePersist();
        assertThat(filledPrePersist.getCreatedAt()).isEqualTo(fixedTime);
    }
}
