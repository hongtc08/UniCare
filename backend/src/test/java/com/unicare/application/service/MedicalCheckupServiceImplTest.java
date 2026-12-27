package com.unicare.application.service;

import com.unicare.application.dto.request.CreateMedicalCheckupRequest;
import com.unicare.application.dto.request.CreateTransferRecordRequest;
import com.unicare.application.dto.request.UpdateMedicalCheckupRequest;
import com.unicare.application.dto.response.MedicalCheckupDetailResponse;
import com.unicare.application.dto.response.TransferReferralPrintResponse;
import com.unicare.application.service.impl.MedicalCheckupServiceImpl;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.DuplicateResourceException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.*;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.ServiceType;
import com.unicare.domain.enums.ShiftStatus;
import com.unicare.domain.enums.UserStatus;
import com.unicare.domain.repository.AppointmentRepository;
import com.unicare.domain.repository.HealthInsuranceRepository;
import com.unicare.domain.repository.HealthRecordRepository;
import com.unicare.domain.repository.MedicalCheckupRepository;
import com.unicare.domain.repository.MedicalStaffRepository;
import com.unicare.domain.repository.TransferRecordRepository;
import com.unicare.domain.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MedicalCheckupServiceImplTest {

    @Mock
    private MedicalCheckupRepository medicalCheckupRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private MedicalStaffRepository medicalStaffRepository;

    @Mock
    private TransferRecordRepository transferRecordRepository;

    @Mock
    private HealthRecordRepository healthRecordRepository;

    @Mock
    private HealthInsuranceRepository healthInsuranceRepository;

    @Mock
    private NotificationDispatchService notificationDispatchService;

    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private MedicalCheckupServiceImpl medicalCheckupService;
    private LocalDate shiftDate;

    private User studentUser;
    private User otherStudentUser;
    private User counselorUser;
    private User otherCounselorUser;
    private User adminUser;

    private Student student;
    private MedicalStaff counselorStaff;
    private MedicalStaff otherCounselorStaff;

    private Shift psychologicalShift;
    private Appointment confirmedAppointment;

    private MedicalCheckup draftCheckup;
    private MedicalCheckup completedCheckup;

    @BeforeEach
    void setUp() {
        medicalCheckupService = new MedicalCheckupServiceImpl(
                medicalCheckupRepository,
                userRepository,
                appointmentRepository,
                medicalStaffRepository,
                transferRecordRepository,
                healthRecordRepository,
                healthInsuranceRepository,
                notificationDispatchService
        );
        shiftDate = LocalDate.now(VIETNAM_ZONE);
        Clock fixedClock = Clock.fixed(
                ZonedDateTime.of(shiftDate, LocalTime.of(14, 20), VIETNAM_ZONE).toInstant(),
                VIETNAM_ZONE
        );
        medicalCheckupService.setClock(fixedClock);
        medicalCheckupService.setEditGraceMinutes(15);

        Faculty faculty = Faculty.builder()
                .id(1)
                .facultyCode("CNPM")
                .facultyName("Công nghệ Phần mềm")
                .build();

        AcademicClass academicClass = AcademicClass.builder()
                .id(1)
                .classCode("SE104.O11")
                .className("Kỹ thuật phần mềm 2024")
                .academicYear("K19")
                .faculty(faculty)
                .build();

        studentUser = User.builder()
                .id(10L)
                .username("sv001")
                .fullName("Nguyễn Văn Sinh Viên")
                .email("sv001@gm.uit.edu.vn")
                .phoneNumber("0901234567")
                .role(Role.SINH_VIEN)
                .status(UserStatus.ACTIVE)
                .build();

        student = Student.builder()
                .id(10L)
                .user(studentUser)
                .studentCode("24521234")
                .academicClass(academicClass)
                .build();
        studentUser.setStudent(student);

        otherStudentUser = User.builder()
                .id(11L)
                .username("sv002")
                .fullName("Trần Thị Khác")
                .role(Role.SINH_VIEN)
                .status(UserStatus.ACTIVE)
                .build();

        counselorUser = User.builder()
                .id(20L)
                .username("cg001")
                .fullName("ThS. Nguyễn Văn A")
                .role(Role.NHAN_VIEN_Y_TE)
                .status(UserStatus.ACTIVE)
                .build();

        counselorStaff = MedicalStaff.builder()
                .id(20L)
                .user(counselorUser)
                .staffCode("NV001")
                .title("CHUYEN_GIA_TAM_LY")
                .specialty("TAM_LY")
                .build();
        counselorUser.setMedicalStaff(counselorStaff);

        otherCounselorUser = User.builder()
                .id(21L)
                .username("cg002")
                .fullName("ThS. Lê Khác Ca")
                .role(Role.NHAN_VIEN_Y_TE)
                .status(UserStatus.ACTIVE)
                .build();

        otherCounselorStaff = MedicalStaff.builder()
                .id(21L)
                .user(otherCounselorUser)
                .staffCode("NV002")
                .title("CHUYEN_GIA_TAM_LY")
                .specialty("TAM_LY")
                .build();
        otherCounselorUser.setMedicalStaff(otherCounselorStaff);

        adminUser = User.builder()
                .id(1L)
                .username("admin")
                .fullName("Ban Quản Lý UniCare")
                .role(Role.BAN_QUAN_LY)
                .status(UserStatus.ACTIVE)
                .build();

        psychologicalShift = Shift.builder()
                .id(51L)
                .shiftDate(shiftDate)
                .startTime(LocalTime.of(14, 0))
                .endTime(LocalTime.of(14, 30))
                .shiftType(ServiceType.TU_VAN_TAM_LY)
                .staff(counselorStaff)
                .room("Phòng Tư vấn Tâm lý 202")
                .maxSlots(1)
                .bookedSlots(1)
                .status(ShiftStatus.FULL)
                .build();

        confirmedAppointment = Appointment.builder()
                .id(100L)
                .appointmentCode("LH2611120001")
                .student(student)
                .shift(psychologicalShift)
                .reasonSymptoms("Căng thẳng kéo dài, khó ngủ trước kỳ thi")
                .status("CONFIRMED")
                .createdAt(OffsetDateTime.now().minusHours(3))
                .build();

        draftCheckup = MedicalCheckup.builder()
                .id(1L)
                .checkupCode("PK2611040001")
                .student(student)
                .staff(counselorStaff)
                .appointment(confirmedAppointment)
                .checkupType("PSYCHOLOGICAL")
                .symptoms("Căng thẳng học tập")
                .diagnosisNotes("Áp lực thi cử mức nhẹ")
                .treatmentSuggestions("Thực hành thư giãn, hít thở 4-7-8")
                .status("DRAFT")
                .createdAt(OffsetDateTime.now())
                .build();

        completedCheckup = MedicalCheckup.builder()
                .id(2L)
                .checkupCode("PK2611040002")
                .student(student)
                .staff(counselorStaff)
                .appointment(confirmedAppointment)
                .checkupType("PSYCHOLOGICAL")
                .symptoms("Lo âu mức vừa")
                .diagnosisNotes("Cần theo dõi thêm giấc ngủ")
                .treatmentSuggestions("Giữ thói quen ngủ đúng giờ")
                .priorityLevel("MEDIUM")
                .schoolSupportSuggestion("Hỗ trợ gia hạn nộp đồ án")
                .ctsvVerifiedAt(OffsetDateTime.now().minusMinutes(30))
                .ctsvNote("Đã tiếp nhận và liên hệ cố vấn học tập")
                .status("COMPLETED")
                .createdAt(OffsetDateTime.now().minusHours(2))
                .completedAt(OffsetDateTime.now().minusHours(1))
                .build();
    }

    @Test
    @DisplayName("createCheckup từ lịch hẹn CONFIRMED: Tự điền triệu chứng tâm lý và tạo phiếu DRAFT")
    void createCheckup_FromConfirmedAppointment_Draft_Success() {
        when(userRepository.findByUsername("cg001")).thenReturn(Optional.of(counselorUser));
        when(appointmentRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(confirmedAppointment));
        when(medicalCheckupRepository.findByAppointmentIdWithDetails(100L)).thenReturn(Optional.empty());
        when(medicalCheckupRepository.existsByCheckupCode(anyString())).thenReturn(false);
        when(medicalCheckupRepository.save(any(MedicalCheckup.class))).thenAnswer(inv -> {
            MedicalCheckup arg = inv.getArgument(0);
            arg.setId(10L);
            return arg;
        });

        CreateMedicalCheckupRequest request = CreateMedicalCheckupRequest.builder()
                .appointmentId(100L)
                .diagnosisNotes("Theo dõi áp lực học tập")
                .treatmentSuggestions("Thực hành hít thở 4-7-8")
                .build();

        MedicalCheckupDetailResponse response = medicalCheckupService.createCheckup(request, "cg001");

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getCheckupCode()).startsWith("PK");
        assertThat(response.getAppointmentId()).isEqualTo(100L);
        assertThat(response.getStudentId()).isEqualTo(10L);
        assertThat(response.getCheckupType()).isEqualTo("PSYCHOLOGICAL");
        assertThat(response.getCheckupTypeLabel()).isEqualTo("Tư vấn tâm lý");
        assertThat(response.getTimelineCategory()).isEqualTo("PSYCHOLOGICAL");
        assertThat(response.getSymptoms()).isEqualTo("Căng thẳng kéo dài, khó ngủ trước kỳ thi");
        assertThat(response.getStatus()).isEqualTo("DRAFT");
        assertThat(response.getCompletedAt()).isNull();
        assertThat(confirmedAppointment.getStatus()).isEqualTo("CONFIRMED");
    }

    @Test
    @DisplayName("createCheckup: Bắt buộc appointmentId và chặn loại phiếu GENERAL")
    void createCheckup_ValidationErrors() {
        CreateMedicalCheckupRequest missingAppt = CreateMedicalCheckupRequest.builder()
                .studentId(10L)
                .symptoms("Lo âu")
                .build();

        assertThatThrownBy(() -> medicalCheckupService.createCheckup(missingAppt, "cg001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("appointmentId");

        when(userRepository.findByUsername("cg001")).thenReturn(Optional.of(counselorUser));
        when(appointmentRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(confirmedAppointment));
        when(medicalCheckupRepository.findByAppointmentIdWithDetails(100L)).thenReturn(Optional.empty());

        CreateMedicalCheckupRequest generalReq = CreateMedicalCheckupRequest.builder()
                .appointmentId(100L)
                .checkupType("GENERAL")
                .build();
        assertThatThrownBy(() -> medicalCheckupService.createCheckup(generalReq, "cg001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("PSYCHOLOGICAL");
    }

    @Test
    @DisplayName("createCheckup: Chặn lịch hẹn đã có phiếu (409), sai chuyên gia phụ trách (403) và lịch chưa CONFIRMED (400)")
    void createCheckup_OwnershipAndDuplicateAndStatusChecks() {
        when(userRepository.findByUsername("cg002")).thenReturn(Optional.of(otherCounselorUser));
        when(appointmentRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(confirmedAppointment));

        CreateMedicalCheckupRequest req = CreateMedicalCheckupRequest.builder().appointmentId(100L).build();
        assertThatThrownBy(() -> medicalCheckupService.createCheckup(req, "cg002"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Chuyên gia tâm lý");

        when(userRepository.findByUsername("cg001")).thenReturn(Optional.of(counselorUser));
        when(medicalCheckupRepository.findByAppointmentIdWithDetails(100L)).thenReturn(Optional.of(draftCheckup));
        assertThatThrownBy(() -> medicalCheckupService.createCheckup(req, "cg001"))
                .isInstanceOf(DuplicateResourceException.class);

        when(medicalCheckupRepository.findByAppointmentIdWithDetails(100L)).thenReturn(Optional.empty());
        confirmedAppointment.setStatus("CANCELED");
        assertThatThrownBy(() -> medicalCheckupService.createCheckup(req, "cg001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("CONFIRMED");
    }

    @Test
    @DisplayName("updateCheckup & completeCheckup: Bắt buộc đủ 3 trường symptoms, diagnosisNotes, treatmentSuggestions khi COMPLETED và khóa Read-only")
    void updateAndCompleteCheckup_RequiresAll3FieldsAndLocksReadOnly() {
        when(userRepository.findByUsername("cg001")).thenReturn(Optional.of(counselorUser));
        when(medicalCheckupRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(draftCheckup));

        UpdateMedicalCheckupRequest missingTreatment = UpdateMedicalCheckupRequest.builder()
                .symptoms("Mất ngủ")
                .diagnosisNotes("Lo âu nhẹ")
                .treatmentSuggestions("   ")
                .priorityLevel("LOW")
                .status("COMPLETED")
                .build();

        assertThatThrownBy(() -> medicalCheckupService.updateCheckup(1L, missingTreatment, "cg001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("treatmentSuggestions");

        when(medicalCheckupRepository.save(any(MedicalCheckup.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateMedicalCheckupRequest validComplete = UpdateMedicalCheckupRequest.builder()
                .symptoms("Mất ngủ, lo âu")
                .diagnosisNotes("Căng thẳng học đường")
                .treatmentSuggestions("Thực hành thở 4-7-8, sắp xếp lịch học")
                .priorityLevel("HIGH")
                .schoolSupportSuggestion("Đề xuất hỗ trợ dời lịch thi")
                .status("COMPLETED")
                .build();

        MedicalCheckupDetailResponse completed = medicalCheckupService.updateCheckup(1L, validComplete, "cg001");
        assertThat(completed.getStatus()).isEqualTo("COMPLETED");
        assertThat(completed.getCompletedAt()).isNotNull();
        assertThat(completed.getPriorityLevel()).isEqualTo("HIGH");
        assertThat(completed.getSchoolSupportSuggestion()).isEqualTo("Đề xuất hỗ trợ dời lịch thi");
        assertThat(completed.getCtsvVerified()).isFalse();
        assertThat(confirmedAppointment.getStatus()).isEqualTo("COMPLETED");
        verify(appointmentRepository).save(confirmedAppointment);

        when(medicalCheckupRepository.findByIdWithDetails(2L)).thenReturn(Optional.of(completedCheckup));
        assertThatThrownBy(() -> medicalCheckupService.updateCheckup(2L, validComplete, "cg001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Read-only");
        assertThatThrownBy(() -> medicalCheckupService.completeCheckup(2L, "cg001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Read-only");
        assertThatThrownBy(() -> medicalCheckupService.deleteCheckup(2L, "cg001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Read-only");
    }

    @Test
    @DisplayName("deleteCheckup: Xóa phiếu DRAFT thành công")
    void deleteCheckup_Draft_Success() {
        when(userRepository.findByUsername("cg001")).thenReturn(Optional.of(counselorUser));
        when(medicalCheckupRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(draftCheckup));

        medicalCheckupService.deleteCheckup(1L, "cg001");
        verify(medicalCheckupRepository).delete(draftCheckup);
    }

    @Test
    @DisplayName("getCheckupByAppointment & getCheckupDetail & getStudentMedicalHistory: Kiểm tra phân quyền và trả dữ liệu")
    void getCheckupAndStudentHistory_SuccessAndSecurity() {
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(medicalCheckupRepository.findByAppointmentIdWithDetails(100L)).thenReturn(Optional.of(completedCheckup));
        when(medicalCheckupRepository.findByIdWithDetails(2L)).thenReturn(Optional.of(completedCheckup));
        when(medicalCheckupRepository.findCompletedTimelineByStudentIdWithDetails(10L)).thenReturn(List.of(completedCheckup, draftCheckup));

        assertThat(medicalCheckupService.getCheckupByAppointment(100L, "sv001").getId()).isEqualTo(2L);
        assertThat(medicalCheckupService.getCheckupDetail(2L, "sv001").getCheckupCode()).isEqualTo("PK2611040002");

        List<MedicalCheckupDetailResponse> history = medicalCheckupService.getStudentMedicalHistory("sv001", null);
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getId()).isEqualTo(2L);
        assertThat(history.get(0).getPriorityLevel()).isEqualTo("MEDIUM");
        assertThat(history.get(0).getSchoolSupportSuggestion()).isEqualTo("Hỗ trợ gia hạn nộp đồ án");
        assertThat(history.get(0).getCtsvVerified()).isTrue();
        assertThat(history.get(0).getCtsvNote()).isEqualTo("Đã tiếp nhận và liên hệ cố vấn học tập");

        when(userRepository.findByUsername("sv002")).thenReturn(Optional.of(otherStudentUser));
        assertThatThrownBy(() -> medicalCheckupService.getCheckupDetail(2L, "sv002"))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> medicalCheckupService.getStudentMedicalHistory("sv001", 99L))
                .isInstanceOf(AccessDeniedException.class);

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(adminUser));
        assertThat(medicalCheckupService.getCheckupDetail(2L, "admin").getCheckupCode()).isEqualTo("PK2611040002");
        assertThat(medicalCheckupService.getStudentMedicalHistory("admin", 10L)).hasSize(1);
        assertThatThrownBy(() -> medicalCheckupService.getStudentMedicalHistory("admin", null))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("createTransferRecord & getTransferReferralPaper: Lập và kết xuất Phiếu đề xuất khám chuyên sâu thành công")
    void createAndGetTransferRecord_Success() {
        when(userRepository.findByUsername("cg001")).thenReturn(Optional.of(counselorUser));
        when(medicalCheckupRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(draftCheckup));
        when(transferRecordRepository.existsByMedicalCheckupId(1L)).thenReturn(false);
        when(transferRecordRepository.existsByRecordCode(anyString())).thenReturn(false);
        when(transferRecordRepository.save(any(TransferRecord.class))).thenAnswer(inv -> {
            TransferRecord tr = inv.getArgument(0);
            tr.setId(55L);
            return tr;
        });
        when(medicalCheckupRepository.save(any(MedicalCheckup.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateTransferRecordRequest trReq = new CreateTransferRecordRequest(
                "Bệnh viện Tâm thần TP.HCM",
                "Cần đánh giá chuyên sâu rối loạn lo âu",
                "Lo âu mức nặng kéo dài",
                null
        );

        MedicalCheckupDetailResponse result = medicalCheckupService.createTransferRecord(1L, trReq, "cg001");
        assertThat(result.getStatus()).isEqualTo("COMPLETED");
        assertThat(result.getPriorityLevel()).isEqualTo("HIGH");
        assertThat(result.getTransferRecord()).isNotNull();
        assertThat(result.getTransferRecord().getTargetHospital()).isEqualTo("Bệnh viện Tâm thần TP.HCM");

        HealthRecord hr = new HealthRecord();
        hr.setHeight(BigDecimal.valueOf(170.0));
        hr.setWeight(BigDecimal.valueOf(60.0));
        hr.setBmi(BigDecimal.valueOf(20.8));
        hr.setBloodType("O");
        when(healthRecordRepository.findByStudentId(10L)).thenReturn(Optional.of(hr));
        when(healthInsuranceRepository.findByStudentIdWithDetails(10L)).thenReturn(Optional.empty());
        when(healthInsuranceRepository.findByStudentId(10L)).thenReturn(Optional.empty());

        TransferReferralPrintResponse printPaper = medicalCheckupService.getTransferReferralPaper(1L, "cg001");
        assertThat(printPaper.getReferringUnitName()).isEqualTo("PHÒNG TƯ VẤN TÂM LÝ HỌC ĐƯỜNG - UNICARE");
        assertThat(printPaper.getTargetHospital()).isEqualTo("Bệnh viện Tâm thần TP.HCM");
        assertThat(printPaper.getCheckupType()).isEqualTo("PSYCHOLOGICAL");
        assertThat(printPaper.getHeight()).isEqualTo(170.0);
        assertThat(printPaper.isInsuranceWarning()).isTrue();
        assertThat(printPaper.getInsuranceStatus()).isEqualTo("MISSING");
        assertThat(printPaper.getInsuranceWarningMessage()).contains("chưa khai báo");

        // Kiểm tra thẻ BHYT đã hết hạn -> vẫn xuất được bản in kèm cờ cảnh báo EXPIRED
        HealthInsurance expiredInsurance = HealthInsurance.builder()
                .cardNumber("SV4792452123456")
                .initialHospital("BV Đa khoa Khu vực Thủ Đức")
                .effectiveDate(LocalDate.now().minusYears(1))
                .expirationDate(LocalDate.now().minusDays(1))
                .build();
        when(healthInsuranceRepository.findByStudentIdWithDetails(10L)).thenReturn(Optional.of(expiredInsurance));
        TransferReferralPrintResponse expiredPaper = medicalCheckupService.getTransferReferralPaper(1L, "cg001");
        assertThat(expiredPaper.isInsuranceWarning()).isTrue();
        assertThat(expiredPaper.getInsuranceStatus()).isEqualTo("EXPIRED");
        assertThat(expiredPaper.getInsuranceWarningMessage()).contains("hết hạn");

        // Kiểm tra thẻ BHYT còn hạn trên 30 ngày -> không cảnh báo
        HealthInsurance activeInsurance = HealthInsurance.builder()
                .cardNumber("SV4792452123456")
                .initialHospital("BV Đa khoa Khu vực Thủ Đức")
                .effectiveDate(LocalDate.now().minusMonths(2))
                .expirationDate(LocalDate.now().plusMonths(6))
                .build();
        when(healthInsuranceRepository.findByStudentIdWithDetails(10L)).thenReturn(Optional.of(activeInsurance));
        TransferReferralPrintResponse activePaper = medicalCheckupService.getTransferReferralPaper(1L, "cg001");
        assertThat(activePaper.isInsuranceWarning()).isFalse();
        assertThat(activePaper.getInsuranceStatus()).isEqualTo("ACTIVE");
        assertThat(activePaper.getInsuranceWarningMessage()).isNull();

        // Kiểm tra thẻ BHYT sắp hết hạn trong 30 ngày -> EXPIRING_SOON, không bật cờ chặn/cảnh báo hết hạn
        HealthInsurance expiringInsurance = HealthInsurance.builder()
                .cardNumber("SV4792452123456")
                .initialHospital("BV Đa khoa Khu vực Thủ Đức")
                .effectiveDate(LocalDate.now().minusMonths(11))
                .expirationDate(LocalDate.now().plusDays(15))
                .build();
        when(healthInsuranceRepository.findByStudentIdWithDetails(10L)).thenReturn(Optional.of(expiringInsurance));
        TransferReferralPrintResponse expiringPaper = medicalCheckupService.getTransferReferralPaper(1L, "cg001");
        assertThat(expiringPaper.isInsuranceWarning()).isFalse();
        assertThat(expiringPaper.getInsuranceStatus()).isEqualTo("EXPIRING_SOON");

        when(medicalCheckupRepository.findByIdWithDetails(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> medicalCheckupService.getCheckupDetail(999L, "cg001"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Kiểm tra constructors, auth, resolveMedicalStaff và các nhánh biên createCheckup")
    void createCheckup_ConstructorsAuthAndAllEdgeBranches() {
        MedicalCheckupServiceImpl twoArgSvc = new MedicalCheckupServiceImpl(medicalCheckupRepository, userRepository);
        MedicalCheckupServiceImpl fourArgSvc = new MedicalCheckupServiceImpl(
                medicalCheckupRepository, userRepository, appointmentRepository, medicalStaffRepository);
        assertThat(fourArgSvc).isNotNull();

        // request == null
        assertThatThrownBy(() -> medicalCheckupService.createCheckup(null, "cg001"))
                .isInstanceOf(BadRequestException.class);

        // null / blank / unknown username
        CreateMedicalCheckupRequest baseReq = CreateMedicalCheckupRequest.builder().appointmentId(100L).build();
        assertThatThrownBy(() -> medicalCheckupService.createCheckup(baseReq, null))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> medicalCheckupService.createCheckup(baseReq, "   "))
                .isInstanceOf(AccessDeniedException.class);
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> medicalCheckupService.createCheckup(baseReq, "ghost"))
                .isInstanceOf(ResourceNotFoundException.class);

        // role != NHAN_VIEN_Y_TE (ADMIN & SINH_VIEN)
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(adminUser));
        assertThatThrownBy(() -> medicalCheckupService.createCheckup(baseReq, "admin"))
                .isInstanceOf(AccessDeniedException.class);
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        assertThatThrownBy(() -> medicalCheckupService.createCheckup(baseReq, "sv001"))
                .isInstanceOf(AccessDeniedException.class);

        // resolveMedicalStaff fallback qua medicalStaffRepository & null repo
        User staffWithoutLink = User.builder()
                .id(30L).username("cg030").fullName("Chuyên gia mới")
                .role(Role.NHAN_VIEN_Y_TE).status(UserStatus.ACTIVE).build();
        when(userRepository.findByUsername("cg030")).thenReturn(Optional.of(staffWithoutLink));
        assertThatThrownBy(() -> twoArgSvc.createCheckup(baseReq, "cg030"))
                .isInstanceOf(ResourceNotFoundException.class);

        when(medicalStaffRepository.findById(30L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> medicalCheckupService.createCheckup(baseReq, "cg030"))
                .isInstanceOf(ResourceNotFoundException.class);

        MedicalStaff repoStaff = MedicalStaff.builder().id(30L).user(staffWithoutLink).staffCode("NV030").build();
        when(medicalStaffRepository.findById(30L)).thenReturn(Optional.of(repoStaff));
        when(appointmentRepository.findByIdWithDetails(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> medicalCheckupService.createCheckup(
                CreateMedicalCheckupRequest.builder().appointmentId(999L).build(), "cg030"))
                .isInstanceOf(ResourceNotFoundException.class);

        // shift == null & shift.staff == null
        when(userRepository.findByUsername("cg001")).thenReturn(Optional.of(counselorUser));
        Appointment noShiftAppt = Appointment.builder().id(101L).student(student).status("CONFIRMED").build();
        when(appointmentRepository.findByIdWithDetails(101L)).thenReturn(Optional.of(noShiftAppt));
        assertThatThrownBy(() -> medicalCheckupService.createCheckup(
                CreateMedicalCheckupRequest.builder().appointmentId(101L).build(), "cg001"))
                .isInstanceOf(AccessDeniedException.class);

        Appointment noStaffAppt = Appointment.builder()
                .id(102L).student(student).shift(Shift.builder().id(1L).staff(null).build()).status("CONFIRMED").build();
        when(appointmentRepository.findByIdWithDetails(102L)).thenReturn(Optional.of(noStaffAppt));
        assertThatThrownBy(() -> medicalCheckupService.createCheckup(
                CreateMedicalCheckupRequest.builder().appointmentId(102L).build(), "cg001"))
                .isInstanceOf(AccessDeniedException.class);

        // appointment.student == null
        Appointment noStudentAppt = Appointment.builder()
                .id(103L).student(null).shift(psychologicalShift).status("CONFIRMED").build();
        when(appointmentRepository.findByIdWithDetails(103L)).thenReturn(Optional.of(noStudentAppt));
        when(medicalCheckupRepository.findByAppointmentIdWithDetails(103L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> medicalCheckupService.createCheckup(
                CreateMedicalCheckupRequest.builder().appointmentId(103L).build(), "cg001"))
                .isInstanceOf(BadRequestException.class);

        // studentId mismatch & studentCode mismatch
        when(appointmentRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(confirmedAppointment));
        when(medicalCheckupRepository.findByAppointmentIdWithDetails(100L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> medicalCheckupService.createCheckup(
                CreateMedicalCheckupRequest.builder().appointmentId(100L).studentId(999L).build(), "cg001"))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> medicalCheckupService.createCheckup(
                CreateMedicalCheckupRequest.builder().appointmentId(100L).studentId(10L).studentCode("WRONG").build(), "cg001"))
                .isInstanceOf(BadRequestException.class);

        // Invalid status & valid aliases + checkupCode collision fallback
        assertThatThrownBy(() -> medicalCheckupService.createCheckup(
                CreateMedicalCheckupRequest.builder()
                        .appointmentId(100L).studentId(10L).studentCode("24521234")
                        .checkupType("TU_VAN_TAM_LY").status("INVALID_STATUS").build(), "cg001"))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> medicalCheckupService.createCheckup(
                CreateMedicalCheckupRequest.builder()
                        .appointmentId(100L).studentId(10L).studentCode("24521234")
                        .priorityLevel("URGENT_BAD").build(), "cg001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Mức độ ưu tiên hỗ trợ không hợp lệ");

        confirmedAppointment.setReasonSymptoms("   ");
        when(medicalCheckupRepository.existsByCheckupCode(anyString())).thenReturn(true);
        when(medicalCheckupRepository.save(any(MedicalCheckup.class))).thenAnswer(inv -> {
            MedicalCheckup mc = inv.getArgument(0);
            mc.setId(88L);
            return mc;
        });

        MedicalCheckupDetailResponse createdImmediate = medicalCheckupService.createCheckup(
                CreateMedicalCheckupRequest.builder()
                        .appointmentId(100L)
                        .checkupType("TAM_LY")
                        .symptoms("Mất ngủ kéo dài")
                        .diagnosisNotes("Lo âu mức vừa")
                        .treatmentSuggestions("Tập hít thở sâu")
                        .priorityLevel("medium")
                        .schoolSupportSuggestion("Hỗ trợ lịch thi")
                        .status("DA_HOAN_TAT")
                        .build(),
                "cg001"
        );
        assertThat(createdImmediate.getStatus()).isEqualTo("COMPLETED");
        assertThat(createdImmediate.getPriorityLevel()).isEqualTo("MEDIUM");
        assertThat(createdImmediate.getSchoolSupportSuggestion()).isEqualTo("Hỗ trợ lịch thi");
        assertThat(createdImmediate.getCtsvVerified()).isFalse();
        assertThat(createdImmediate.getCheckupCode()).startsWith("PK");
    }

    @Test
    @DisplayName("updateCheckup & completeCheckup: kiểm tra lưu nháp, complete trực tiếp, thiếu từng field và sai chuyên gia")
    void updateAndCompleteCheckup_AllValidationAndRoleBranches() {
        when(userRepository.findByUsername("cg001")).thenReturn(Optional.of(counselorUser));
        when(userRepository.findByUsername("cg002")).thenReturn(Optional.of(otherCounselorUser));

        assertThatThrownBy(() -> medicalCheckupService.updateCheckup(1L, null, "cg001"))
                .isInstanceOf(BadRequestException.class);

        when(medicalCheckupRepository.findByIdWithDetails(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> medicalCheckupService.updateCheckup(999L, new UpdateMedicalCheckupRequest(), "cg001"))
                .isInstanceOf(ResourceNotFoundException.class);

        // staff == null & wrong staff
        MedicalCheckup noStaffCheckup = MedicalCheckup.builder().id(5L).staff(null).status("DRAFT").build();
        when(medicalCheckupRepository.findByIdWithDetails(5L)).thenReturn(Optional.of(noStaffCheckup));
        assertThatThrownBy(() -> medicalCheckupService.completeCheckup(5L, "cg001"))
                .isInstanceOf(AccessDeniedException.class);

        when(medicalCheckupRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(draftCheckup));
        assertThatThrownBy(() -> medicalCheckupService.completeCheckup(1L, "cg002"))
                .isInstanceOf(AccessDeniedException.class);

        // updateCheckup DRAFT with NHAP alias
        when(medicalCheckupRepository.save(any(MedicalCheckup.class))).thenAnswer(inv -> inv.getArgument(0));
        UpdateMedicalCheckupRequest draftReq = UpdateMedicalCheckupRequest.builder()
                .checkupType("PSYCHOLOGICAL")
                .symptoms("   ")
                .diagnosisNotes("Nháp")
                .treatmentSuggestions("Nháp")
                .status("NHAP")
                .build();
        MedicalCheckupDetailResponse stillDraft = medicalCheckupService.updateCheckup(1L, draftReq, "cg001");
        assertThat(stillDraft.getStatus()).isEqualTo("DRAFT");

        // Missing symptoms on completeCheckup
        assertThatThrownBy(() -> medicalCheckupService.completeCheckup(1L, "cg001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("symptoms");

        // Missing diagnosisNotes on completeCheckup
        draftCheckup.setSymptoms("Có biểu hiện lo âu");
        draftCheckup.setDiagnosisNotes("   ");
        assertThatThrownBy(() -> medicalCheckupService.completeCheckup(1L, "cg001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("diagnosisNotes");

        // Missing priorityLevel on completeCheckup
        draftCheckup.setDiagnosisNotes("Tóm tắt tư vấn");
        draftCheckup.setTreatmentSuggestions("Đề xuất thư giãn");
        draftCheckup.setPriorityLevel(null);
        assertThatThrownBy(() -> medicalCheckupService.completeCheckup(1L, "cg001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("mức độ ưu tiên hỗ trợ");

        // completeCheckup happy path with appointment == null
        draftCheckup.setPriorityLevel("LOW");
        draftCheckup.setAppointment(null);
        MedicalCheckupDetailResponse done = medicalCheckupService.completeCheckup(1L, "cg001");
        assertThat(done.getStatus()).isEqualTo("COMPLETED");
        assertThat(done.getPriorityLevel()).isEqualTo("LOW");
    }

    @Test
    @DisplayName("Kiểm tra getCheckupByAppointment, getStudentMedicalHistory, createTransferRecord và getTransferReferralPaper edge cases")
    void queryAndTransfer_AllEdgeBranches() {
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(adminUser));
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(userRepository.findByUsername("sv002")).thenReturn(Optional.of(otherStudentUser));
        when(userRepository.findByUsername("cg001")).thenReturn(Optional.of(counselorUser));

        // getCheckupByAppointment: admin 200 (Read-only), not found 404, wrong student 403, counselor 200
        when(medicalCheckupRepository.findByAppointmentIdWithDetails(100L)).thenReturn(Optional.of(completedCheckup));
        assertThat(medicalCheckupService.getCheckupByAppointment(100L, "admin").getId()).isEqualTo(2L);
        when(medicalCheckupRepository.findByAppointmentIdWithDetails(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> medicalCheckupService.getCheckupByAppointment(999L, "cg001"))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> medicalCheckupService.getCheckupByAppointment(100L, "sv002"))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(medicalCheckupService.getCheckupByAppointment(100L, "cg001").getId()).isEqualTo(2L);

        // getStudentMedicalHistory: non-student 403, null list, sorting completedAt == null
        assertThatThrownBy(() -> medicalCheckupService.getStudentMedicalHistory("cg001", null))
                .isInstanceOf(AccessDeniedException.class);
        when(medicalCheckupRepository.findCompletedTimelineByStudentIdWithDetails(10L)).thenReturn(null);
        assertThat(medicalCheckupService.getStudentMedicalHistory("sv001", null)).isEmpty();

        MedicalCheckup completedNoCompletedAt = MedicalCheckup.builder()
                .id(3L).checkupCode("PK003").student(student).staff(counselorStaff)
                .status("COMPLETED").createdAt(OffsetDateTime.now().minusDays(3)).completedAt(null).build();
        when(medicalCheckupRepository.findCompletedTimelineByStudentIdWithDetails(10L))
                .thenReturn(List.of(completedNoCompletedAt, completedCheckup));
        assertThat(medicalCheckupService.getStudentMedicalHistory("sv001", 10L)).hasSize(2);

        // createTransferRecord validation errors
        assertThatThrownBy(() -> medicalCheckupService.createTransferRecord(1L, null, "cg001"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> medicalCheckupService.createTransferRecord(
                1L, new CreateTransferRecordRequest("   ", "Lý do", "Tình trạng", null), "cg001"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> medicalCheckupService.createTransferRecord(
                1L, new CreateTransferRecordRequest("A".repeat(151), "Lý do", "Tình trạng", null), "cg001"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> medicalCheckupService.createTransferRecord(
                1L, new CreateTransferRecordRequest("BV", "   ", "Tình trạng", null), "cg001"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> medicalCheckupService.createTransferRecord(
                1L, new CreateTransferRecordRequest("BV", "Lý do", "   ", null), "cg001"))
                .isInstanceOf(BadRequestException.class);

        // Duplicate transfer & auto-fill blank checkup fields + code collision fallback
        when(medicalCheckupRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(draftCheckup));
        when(transferRecordRepository.existsByMedicalCheckupId(1L)).thenReturn(true);
        CreateTransferRecordRequest validTr = new CreateTransferRecordRequest(
                "BV Tâm thần TW", "Lý do", "Tình trạng", OffsetDateTime.now());
        assertThatThrownBy(() -> medicalCheckupService.createTransferRecord(1L, validTr, "cg001"))
                .isInstanceOf(DuplicateResourceException.class);

        MedicalCheckup blankDraft = MedicalCheckup.builder()
                .id(7L).checkupCode("PK007").student(student).staff(counselorStaff)
                .appointment(null).checkupType("PSYCHOLOGICAL").status("DRAFT")
                .symptoms("  ").diagnosisNotes(null).treatmentSuggestions("").build();
        when(medicalCheckupRepository.findByIdWithDetails(7L)).thenReturn(Optional.of(blankDraft));
        when(transferRecordRepository.existsByMedicalCheckupId(7L)).thenReturn(false);
        when(transferRecordRepository.existsByRecordCode(anyString())).thenReturn(true);
        when(transferRecordRepository.save(any(TransferRecord.class))).thenAnswer(inv -> inv.getArgument(0));
        when(medicalCheckupRepository.save(any(MedicalCheckup.class))).thenAnswer(inv -> inv.getArgument(0));

        MedicalCheckupDetailResponse trSaved = medicalCheckupService.createTransferRecord(7L, validTr, "cg001");
        assertThat(trSaved.getSymptoms()).isEqualTo("Tình trạng");
        assertThat(trSaved.getDiagnosisNotes()).isEqualTo("Lý do");

        // getTransferReferralPaper: other student 403, missing transfer 404, fallback repo + HealthInsurance + admin 200 (Read-only)
        when(medicalCheckupRepository.findByIdWithDetails(2L)).thenReturn(Optional.of(completedCheckup));
        assertThatThrownBy(() -> medicalCheckupService.getTransferReferralPaper(2L, "sv002"))
                .isInstanceOf(AccessDeniedException.class);
        when(transferRecordRepository.findByMedicalCheckupId(2L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> medicalCheckupService.getTransferReferralPaper(2L, "sv001"))
                .isInstanceOf(ResourceNotFoundException.class);

        TransferRecord repoTr = TransferRecord.builder()
                .id(90L).recordCode("CV090").medicalCheckup(completedCheckup)
                .targetHospital("BV Tâm thần")
                .transferReason("Cần đánh giá").currentCondition("Lo âu")
                .transferredAt(OffsetDateTime.now()).build();
        when(transferRecordRepository.findByMedicalCheckupId(2L)).thenReturn(Optional.of(repoTr));
        HealthInsurance hi = HealthInsurance.builder()
                .id(1L).cardNumber("SV1234567890").student(student)
                .effectiveDate(LocalDate.now().minusMonths(1))
                .expirationDate(LocalDate.now().plusMonths(11))
                .initialHospital("BV Thủ Đức").build();
        when(healthRecordRepository.findByStudentId(10L)).thenReturn(Optional.empty());
        when(healthInsuranceRepository.findByStudentIdWithDetails(10L)).thenReturn(Optional.of(hi));

        TransferReferralPrintResponse svPaper = medicalCheckupService.getTransferReferralPaper(2L, "sv001");
        assertThat(svPaper.getInsuranceCardNumber()).isEqualTo("SV1234567890");
        assertThat(svPaper.getRecordCode()).isEqualTo("CV090");

        TransferReferralPrintResponse adminPaper = medicalCheckupService.getTransferReferralPaper(2L, "admin");
        assertThat(adminPaper.getRecordCode()).isEqualTo("CV090");

        // Chặn admin thực hiện các thao tác ghi/xóa/hoàn tất phiếu tư vấn
        assertThatThrownBy(() -> medicalCheckupService.updateCheckup(1L, new UpdateMedicalCheckupRequest(), "admin"))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> medicalCheckupService.completeCheckup(1L, "admin"))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> medicalCheckupService.deleteCheckup(1L, "admin"))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> medicalCheckupService.createTransferRecord(1L, validTr, "admin"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Hoàn tất phiếu tư vấn kích hoạt notifyCounselingCompleted, lưu nháp thì không")
    void completeCheckup_TriggersCounselingCompletedNotificationOnlyWhenCompleted() {
        when(userRepository.findByUsername("cg001")).thenReturn(Optional.of(counselorUser));
        when(medicalCheckupRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(draftCheckup));
        when(medicalCheckupRepository.save(any(MedicalCheckup.class))).thenAnswer(inv -> inv.getArgument(0));

        draftCheckup.setPriorityLevel("MEDIUM");
        medicalCheckupService.completeCheckup(1L, "cg001");

        verify(notificationDispatchService, times(1)).notifyCounselingCompleted(draftCheckup);
    }

    @Test
    @DisplayName("createCheckup, updateCheckup và createTransferRecord chỉ gửi notifyCounselingCompleted khi COMPLETED")
    void createUpdateAndTransfer_TriggerCounselingCompletedNotificationOnlyWhenCompleted() {
        when(userRepository.findByUsername("cg001")).thenReturn(Optional.of(counselorUser));
        when(appointmentRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(confirmedAppointment));
        when(medicalCheckupRepository.findByAppointmentIdWithDetails(100L)).thenReturn(Optional.empty());
        when(medicalCheckupRepository.existsByCheckupCode(anyString())).thenReturn(false);
        when(medicalCheckupRepository.save(any(MedicalCheckup.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1. createCheckup DRAFT -> không gửi thông báo
        CreateMedicalCheckupRequest createDraftReq = CreateMedicalCheckupRequest.builder()
                .appointmentId(100L)
                .symptoms("Lo âu nhẹ")
                .status("DRAFT")
                .build();
        medicalCheckupService.createCheckup(createDraftReq, "cg001");
        verify(notificationDispatchService, never()).notifyCounselingCompleted(any());

        // 2. createCheckup COMPLETED -> gửi thông báo 1 lần
        CreateMedicalCheckupRequest createCompletedReq = CreateMedicalCheckupRequest.builder()
                .appointmentId(100L)
                .symptoms("Lo âu kéo dài")
                .diagnosisNotes("Cần theo dõi định kỳ")
                .treatmentSuggestions("Thực hành thở 4-7-8")
                .priorityLevel("MEDIUM")
                .schoolSupportSuggestion("Theo dõi học vụ")
                .status("COMPLETED")
                .build();
        medicalCheckupService.createCheckup(createCompletedReq, "cg001");
        verify(notificationDispatchService, times(1)).notifyCounselingCompleted(any(MedicalCheckup.class));

        // 3. updateCheckup DRAFT -> không tăng số lần gọi
        when(medicalCheckupRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(draftCheckup));
        UpdateMedicalCheckupRequest updateDraftReq = UpdateMedicalCheckupRequest.builder()
                .symptoms("Cập nhật nháp")
                .status("DRAFT")
                .build();
        medicalCheckupService.updateCheckup(1L, updateDraftReq, "cg001");
        verify(notificationDispatchService, times(1)).notifyCounselingCompleted(any(MedicalCheckup.class));

        // 4. updateCheckup COMPLETED -> tăng lên 2 lần
        UpdateMedicalCheckupRequest updateCompletedReq = UpdateMedicalCheckupRequest.builder()
                .symptoms("Mất ngủ, căng thẳng")
                .diagnosisNotes("Căng thẳng mức độ vừa")
                .treatmentSuggestions("Nghỉ ngơi, tái khám sau 2 tuần")
                .priorityLevel("HIGH")
                .status("COMPLETED")
                .build();
        medicalCheckupService.updateCheckup(1L, updateCompletedReq, "cg001");
        verify(notificationDispatchService, times(2)).notifyCounselingCompleted(any(MedicalCheckup.class));

        // 5. createTransferRecord (tự động chuyển sang COMPLETED) -> tăng lên 3 lần
        MedicalCheckup transferDraft = MedicalCheckup.builder()
                .id(77L)
                .checkupCode("PK2612200077")
                .student(student)
                .staff(counselorStaff)
                .appointment(confirmedAppointment)
                .checkupType("PSYCHOLOGICAL")
                .status("DRAFT")
                .build();
        when(medicalCheckupRepository.findByIdWithDetails(77L)).thenReturn(Optional.of(transferDraft));
        when(transferRecordRepository.existsByMedicalCheckupId(77L)).thenReturn(false);
        when(transferRecordRepository.existsByRecordCode(anyString())).thenReturn(false);
        when(transferRecordRepository.save(any(TransferRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateTransferRecordRequest transferReq = new CreateTransferRecordRequest(
                "Bệnh viện Tâm thần TP.HCM",
                "Cần đánh giá chuyên sâu",
                "Lo âu mức nặng kéo dài",
                null
        );
        medicalCheckupService.createTransferRecord(77L, transferReq, "cg001");
        verify(notificationDispatchService, times(3)).notifyCounselingCompleted(any(MedicalCheckup.class));
        verify(notificationDispatchService, times(1)).notifyCounselingCompleted(transferDraft);
    }

    @Test
    @DisplayName("BE1-1: Sinh viên xem phiếu chưa được CTSV xác nhận sẽ bị ẩn toàn bộ nội dung chuyên môn và chặn xuất phiếu chuyển viện")
    void studentViewsUnverifiedCheckup_MasksClinicalFieldsAndBlocksTransferPrint() {
        TransferRecord transfer = TransferRecord.builder()
                .id(80L)
                .recordCode("CV2612270080")
                .targetHospital("Bệnh viện Tâm thần TP.HCM")
                .transferReason("Cần đánh giá chuyên sâu")
                .currentCondition("Lo âu mức nặng")
                .transferredAt(OffsetDateTime.now(VIETNAM_ZONE).minusMinutes(10))
                .build();

        MedicalCheckup unverifiedCompleted = MedicalCheckup.builder()
                .id(30L)
                .checkupCode("PK2612270030")
                .student(student)
                .staff(counselorStaff)
                .appointment(confirmedAppointment)
                .checkupType("PSYCHOLOGICAL")
                .symptoms("Mất ngủ, căng thẳng kéo dài")
                .diagnosisNotes("Cần theo dõi lo âu mức vừa")
                .treatmentSuggestions("Thực hành thở 4-7-8")
                .priorityLevel("HIGH")
                .schoolSupportSuggestion("Hỗ trợ gia hạn nộp đồ án")
                .ctsvVerifiedAt(null)
                .ctsvNote("Ghi chú nội bộ chưa duyệt")
                .status("COMPLETED")
                .createdAt(OffsetDateTime.now(VIETNAM_ZONE).minusHours(1))
                .completedAt(OffsetDateTime.now(VIETNAM_ZONE).minusMinutes(30))
                .transferRecord(transfer)
                .build();

        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(userRepository.findByUsername("cg001")).thenReturn(Optional.of(counselorUser));
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(adminUser));
        when(medicalCheckupRepository.findCompletedTimelineByStudentIdWithDetails(10L))
                .thenReturn(List.of(unverifiedCompleted));
        when(medicalCheckupRepository.findByIdWithDetails(30L)).thenReturn(Optional.of(unverifiedCompleted));
        when(medicalCheckupRepository.findByAppointmentIdWithDetails(100L)).thenReturn(Optional.of(unverifiedCompleted));

        // 1. Sinh viên xem lịch sử tư vấn -> ẩn toàn bộ nội dung chuyên môn, giữ metadata
        List<MedicalCheckupDetailResponse> history = medicalCheckupService.getStudentMedicalHistory("sv001", null);
        assertThat(history).hasSize(1);
        MedicalCheckupDetailResponse maskedHistory = history.get(0);
        assertThat(maskedHistory.getId()).isEqualTo(30L);
        assertThat(maskedHistory.getCheckupCode()).isEqualTo("PK2612270030");
        assertThat(maskedHistory.getCheckupType()).isEqualTo("PSYCHOLOGICAL");
        assertThat(maskedHistory.getStatus()).isEqualTo("COMPLETED");
        assertThat(maskedHistory.getDoctorName()).isEqualTo("ThS. Nguyễn Văn A");
        assertThat(maskedHistory.getAppointmentId()).isEqualTo(100L);
        assertThat(maskedHistory.getCtsvVerified()).isFalse();
        assertThat(maskedHistory.getCtsvVerifiedAt()).isNull();
        assertThat(maskedHistory.getCtsvNote()).isNull();
        assertThat(maskedHistory.getSymptoms()).isNull();
        assertThat(maskedHistory.getDiagnosisNotes()).isNull();
        assertThat(maskedHistory.getTreatmentSuggestions()).isNull();
        assertThat(maskedHistory.getPriorityLevel()).isNull();
        assertThat(maskedHistory.getSchoolSupportSuggestion()).isNull();
        assertThat(maskedHistory.getTransferRecord()).isNull();

        // 2. Sinh viên xem chi tiết & theo appointment -> cũng bị ẩn
        MedicalCheckupDetailResponse maskedDetail = medicalCheckupService.getCheckupDetail(30L, "sv001");
        assertThat(maskedDetail.getCtsvVerified()).isFalse();
        assertThat(maskedDetail.getSymptoms()).isNull();
        assertThat(maskedDetail.getDiagnosisNotes()).isNull();
        assertThat(maskedDetail.getTransferRecord()).isNull();

        MedicalCheckupDetailResponse maskedByAppt = medicalCheckupService.getCheckupByAppointment(100L, "sv001");
        assertThat(maskedByAppt.getCtsvVerified()).isFalse();
        assertThat(maskedByAppt.getSymptoms()).isNull();
        assertThat(maskedByAppt.getSchoolSupportSuggestion()).isNull();
        assertThat(maskedByAppt.getTransferRecord()).isNull();

        // 3. Sinh viên xuất phiếu chuyển viện chưa được CTSV duyệt -> 403
        assertThatThrownBy(() -> medicalCheckupService.getTransferReferralPaper(30L, "sv001"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("CTSV");

        // 4. Chuyên gia tâm lý & Ban quản lý vẫn xem được đầy đủ
        MedicalCheckupDetailResponse doctorView = medicalCheckupService.getCheckupDetail(30L, "cg001");
        assertThat(doctorView.getSymptoms()).isEqualTo("Mất ngủ, căng thẳng kéo dài");
        assertThat(doctorView.getDiagnosisNotes()).isEqualTo("Cần theo dõi lo âu mức vừa");
        assertThat(doctorView.getSchoolSupportSuggestion()).isEqualTo("Hỗ trợ gia hạn nộp đồ án");
        assertThat(doctorView.getTransferRecord()).isNotNull();

        MedicalCheckupDetailResponse adminView = medicalCheckupService.getCheckupDetail(30L, "admin");
        assertThat(adminView.getSymptoms()).isEqualTo("Mất ngủ, căng thẳng kéo dài");
        assertThat(adminView.getSchoolSupportSuggestion()).isEqualTo("Hỗ trợ gia hạn nộp đồ án");
        assertThat(adminView.getTransferRecord()).isNotNull();
    }

    @Test
    @DisplayName("BE1-2: Kiểm tra ranh giới khóa sửa theo endTime + 15 phút (14:45 cho phép, 14:46 chặn) trên cả 4 thao tác ghi")
    void shiftEditDeadline_Default15MinutesGraceBoundary() {
        when(userRepository.findByUsername("cg001")).thenReturn(Optional.of(counselorUser));
        when(appointmentRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(confirmedAppointment));
        when(medicalCheckupRepository.findByAppointmentIdWithDetails(100L)).thenReturn(Optional.empty());
        when(medicalCheckupRepository.existsByCheckupCode(anyString())).thenReturn(false);
        when(medicalCheckupRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(draftCheckup));
        when(medicalCheckupRepository.save(any(MedicalCheckup.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transferRecordRepository.existsByMedicalCheckupId(1L)).thenReturn(false);

        OffsetDateTime expectedDeadline = ZonedDateTime.of(shiftDate, LocalTime.of(14, 45), VIETNAM_ZONE).toOffsetDateTime();

        // Tại đúng mốc 14:45 -> vẫn cho phép và editLockedByTime = false
        medicalCheckupService.setClock(Clock.fixed(expectedDeadline.toInstant(), VIETNAM_ZONE));

        MedicalCheckupDetailResponse createdAtBoundary = medicalCheckupService.createCheckup(
                CreateMedicalCheckupRequest.builder().appointmentId(100L).symptoms("Lo âu").status("DRAFT").build(),
                "cg001");
        assertThat(createdAtBoundary.getEditGraceMinutes()).isEqualTo(15);
        assertThat(createdAtBoundary.getEditDeadline()).isEqualTo(expectedDeadline);
        assertThat(createdAtBoundary.getEditLockedByTime()).isFalse();

        UpdateMedicalCheckupRequest updateReq = UpdateMedicalCheckupRequest.builder()
                .symptoms("Lo âu")
                .diagnosisNotes("Tóm tắt")
                .treatmentSuggestions("Hít thở sâu")
                .priorityLevel("LOW")
                .status("DRAFT")
                .build();
        MedicalCheckupDetailResponse updatedAtBoundary = medicalCheckupService.updateCheckup(1L, updateReq, "cg001");
        assertThat(updatedAtBoundary.getEditLockedByTime()).isFalse();

        // Sau mốc 1 phút (14:46) -> chặn toàn bộ create / update / complete / createTransferRecord
        OffsetDateTime afterDeadline = ZonedDateTime.of(shiftDate, LocalTime.of(14, 46), VIETNAM_ZONE).toOffsetDateTime();
        medicalCheckupService.setClock(Clock.fixed(afterDeadline.toInstant(), VIETNAM_ZONE));

        assertThatThrownBy(() -> medicalCheckupService.createCheckup(
                CreateMedicalCheckupRequest.builder().appointmentId(100L).symptoms("Lo âu").build(), "cg001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Đã quá thời hạn")
                .hasMessageContaining("14:45");

        assertThatThrownBy(() -> medicalCheckupService.updateCheckup(1L, updateReq, "cg001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Đã quá thời hạn")
                .hasMessageContaining("14:45");

        assertThatThrownBy(() -> medicalCheckupService.completeCheckup(1L, "cg001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Đã quá thời hạn")
                .hasMessageContaining("14:45");

        CreateTransferRecordRequest transferReq = new CreateTransferRecordRequest(
                "Bệnh viện Tâm thần TP.HCM", "Cần đánh giá", "Lo âu nặng", null);
        assertThatThrownBy(() -> medicalCheckupService.createTransferRecord(1L, transferReq, "cg001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Đã quá thời hạn")
                .hasMessageContaining("14:45");

        // Kiểm tra response khi đọc sau giờ khóa -> editLockedByTime = true
        MedicalCheckupDetailResponse lockedView = medicalCheckupService.getCheckupDetail(1L, "cg001");
        assertThat(lockedView.getEditGraceMinutes()).isEqualTo(15);
        assertThat(lockedView.getEditDeadline()).isEqualTo(expectedDeadline);
        assertThat(lockedView.getEditLockedByTime()).isTrue();
    }

    @Test
    @DisplayName("BE1-2: Với graceMinutes = 0, khóa cứng đúng giờ kết thúc ca (14:30 cho phép, 14:31 chặn)")
    void shiftEditDeadline_ZeroGraceMinutes() {
        medicalCheckupService.setEditGraceMinutes(0);
        when(userRepository.findByUsername("cg001")).thenReturn(Optional.of(counselorUser));
        when(medicalCheckupRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(draftCheckup));
        when(medicalCheckupRepository.save(any(MedicalCheckup.class))).thenAnswer(inv -> inv.getArgument(0));

        OffsetDateTime exactEnd = ZonedDateTime.of(shiftDate, LocalTime.of(14, 30), VIETNAM_ZONE).toOffsetDateTime();
        medicalCheckupService.setClock(Clock.fixed(exactEnd.toInstant(), VIETNAM_ZONE));

        draftCheckup.setPriorityLevel("MEDIUM");
        MedicalCheckupDetailResponse doneAtEnd = medicalCheckupService.completeCheckup(1L, "cg001");
        assertThat(doneAtEnd.getStatus()).isEqualTo("COMPLETED");
        assertThat(doneAtEnd.getEditGraceMinutes()).isEqualTo(0);
        assertThat(doneAtEnd.getEditDeadline()).isEqualTo(exactEnd);
        assertThat(doneAtEnd.getEditLockedByTime()).isFalse();

        // Reset draft & thử lúc 14:31 -> chặn
        draftCheckup.setStatus("DRAFT");
        OffsetDateTime oneMinAfterEnd = ZonedDateTime.of(shiftDate, LocalTime.of(14, 31), VIETNAM_ZONE).toOffsetDateTime();
        medicalCheckupService.setClock(Clock.fixed(oneMinAfterEnd.toInstant(), VIETNAM_ZONE));

        assertThatThrownBy(() -> medicalCheckupService.completeCheckup(1L, "cg001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Đã quá thời hạn")
                .hasMessageContaining("14:30");
    }
}
