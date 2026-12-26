package com.unicare.application.service;

import com.unicare.application.dto.request.CancelAppointmentRequest;
import com.unicare.application.dto.request.CreateAppointmentRequest;
import com.unicare.application.dto.request.RescheduleAppointmentRequest;
import com.unicare.application.dto.response.AppointmentResponse;
import com.unicare.application.service.NotificationDispatchService;
import com.unicare.application.service.impl.AppointmentServiceImpl;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.DuplicateResourceException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.Appointment;
import com.unicare.domain.entity.Dass21AiAnalysis;
import com.unicare.domain.entity.Dass21Result;
import com.unicare.domain.entity.MedicalStaff;
import com.unicare.domain.entity.Shift;
import com.unicare.domain.entity.Student;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.ServiceType;
import com.unicare.domain.enums.ShiftStatus;
import com.unicare.domain.enums.UserStatus;
import com.unicare.domain.repository.AppointmentRepository;
import com.unicare.domain.repository.Dass21ResultRepository;
import com.unicare.domain.repository.ShiftRepository;
import com.unicare.domain.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceImplTest {

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private ShiftRepository shiftRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationDispatchService notificationDispatchService;

    @InjectMocks
    private AppointmentServiceImpl appointmentService;

    private User studentUser;
    private User otherStudentUser;
    private User doctorUser;
    private User otherDoctorUser;
    private User adminUser;
    private Student student;
    private MedicalStaff medicalStaff;
    private Shift currentShift;
    private Shift targetShift;
    private Appointment appointment;
    private LocalDate futureDate;

    @BeforeEach
    void setUp() {
        studentUser = User.builder()
                .id(10L)
                .username("sv001")
                .fullName("Nguyễn Văn Sinh Viên")
                .role(Role.SINH_VIEN)
                .status(UserStatus.ACTIVE)
                .build();

        otherStudentUser = User.builder()
                .id(11L)
                .username("sv002")
                .fullName("Trần Thị Khác")
                .role(Role.SINH_VIEN)
                .status(UserStatus.ACTIVE)
                .build();

        doctorUser = User.builder()
                .id(20L)
                .username("bs001")
                .fullName("BS. Lê Y Tế")
                .role(Role.NHAN_VIEN_Y_TE)
                .status(UserStatus.ACTIVE)
                .build();

        otherDoctorUser = User.builder()
                .id(21L)
                .username("bs002")
                .fullName("BS. Phạm Khác Ca")
                .role(Role.NHAN_VIEN_Y_TE)
                .status(UserStatus.ACTIVE)
                .build();

        adminUser = User.builder()
                .id(1L)
                .username("admin01")
                .fullName("Quản Trị Viên")
                .role(Role.BAN_QUAN_LY)
                .status(UserStatus.ACTIVE)
                .build();

        student = Student.builder()
                .id(10L)
                .user(studentUser)
                .studentCode("SV20260001")
                .build();
        studentUser.setStudent(student);

        medicalStaff = MedicalStaff.builder()
                .id(20L)
                .user(doctorUser)
                .staffCode("NVYT001")
                .title("Bác sĩ")
                .specialty("Nội tổng quát")
                .build();

        futureDate = LocalDate.now().plusDays(2);
        currentShift = Shift.builder()
                .id(101L)
                .staff(medicalStaff)
                .shiftDate(futureDate)
                .startTime(LocalTime.of(8, 0))
                .endTime(LocalTime.of(10, 0))
                .shiftType(ServiceType.KHAM_DA_KHOA)
                .room("P101")
                .maxSlots(5)
                .bookedSlots(5)
                .status(ShiftStatus.FULL)
                .build();

        targetShift = Shift.builder()
                .id(102L)
                .staff(medicalStaff)
                .shiftDate(futureDate)
                .startTime(LocalTime.of(14, 0))
                .endTime(LocalTime.of(16, 0))
                .shiftType(ServiceType.KHAM_DA_KHOA)
                .room("P102")
                .maxSlots(5)
                .bookedSlots(4)
                .status(ShiftStatus.OPEN)
                .build();

        appointment = Appointment.builder()
                .id(1L)
                .appointmentCode("LH2611040001")
                .student(student)
                .shift(currentShift)
                .reasonSymptoms("Đau bụng sốt nhẹ")
                .status("CONFIRMED")
                .createdAt(OffsetDateTime.now())
                .isReminded(false)
                .build();
    }

    // =========================================================================
    // 0. Tests for createAppointment (BE1 - SP3-01)
    // =========================================================================

    @Test
    @DisplayName("Đặt lịch hẹn thành công: Khóa bi quan Shift, tạo CONFIRMED kèm mã hẹn, tăng booked_slots và đổi sang FULL khi chạm max_slots")
    void createAppointment_Success_LastSlot_TurnsShiftFull() {
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(shiftRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(targetShift));
        when(appointmentRepository.existsByStudentIdAndShiftIdAndStatus(10L, 102L, "CONFIRMED")).thenReturn(false);
        when(appointmentRepository.existsOverlappingAppointment(
                10L, futureDate, LocalTime.of(14, 0), LocalTime.of(16, 0), "CONFIRMED")).thenReturn(false);
        when(appointmentRepository.findByAppointmentCode(anyString()))
                .thenReturn(Optional.of(appointment))
                .thenReturn(Optional.empty());
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            a.setId(50L);
            return a;
        });

        CreateAppointmentRequest request = new CreateAppointmentRequest(102L, "  Đau đầu, chóng mặt 2 ngày  ");
        AppointmentResponse response = appointmentService.createAppointment(request, "sv001");

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(50L);
        assertThat(response.getStatus()).isEqualTo("CONFIRMED");
        assertThat(response.getAppointmentCode()).startsWith("LH").hasSize(12);
        assertThat(response.getReasonSymptoms()).isEqualTo("Đau đầu, chóng mặt 2 ngày");
        assertThat(response.getShiftId()).isEqualTo(102L);

        // booked_slots tăng từ 4 lên 5 (= max_slots) -> đổi sang FULL
        assertThat(targetShift.getBookedSlots()).isEqualTo(5);
        assertThat(targetShift.getStatus()).isEqualTo(ShiftStatus.FULL);
        verify(shiftRepository).findByIdForUpdate(102L);
        verify(shiftRepository).save(targetShift);
        verify(appointmentRepository).save(any(Appointment.class));
        verify(notificationDispatchService).notifyAppointmentBooked(any(Appointment.class));
    }

    @Test
    @DisplayName("Đặt lịch hẹn thành công khi ca khám còn nhiều chỗ (bookedSlots null & triệu chứng rỗng): giữ nguyên trạng thái OPEN")
    void createAppointment_Success_RemainsOpen() {
        targetShift.setBookedSlots(null);
        targetShift.setMaxSlots(5);
        studentUser.setStudent(null);

        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(shiftRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(targetShift));
        when(appointmentRepository.existsByStudentIdAndShiftIdAndStatus(10L, 102L, "CONFIRMED")).thenReturn(false);
        when(appointmentRepository.existsOverlappingAppointment(
                10L, futureDate, LocalTime.of(14, 0), LocalTime.of(16, 0), "CONFIRMED")).thenReturn(false);
        when(appointmentRepository.findByAppointmentCode(anyString())).thenReturn(Optional.empty());
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateAppointmentRequest request = new CreateAppointmentRequest(102L, "   ");
        AppointmentResponse response = appointmentService.createAppointment(request, "sv001");

        assertThat(response.getStatus()).isEqualTo("CONFIRMED");
        assertThat(response.getReasonSymptoms()).isNull();
        assertThat(targetShift.getBookedSlots()).isEqualTo(1);
        assertThat(targetShift.getStatus()).isEqualTo(ShiftStatus.OPEN);

        CreateAppointmentRequest nullSymptomsRequest = new CreateAppointmentRequest(102L, null);
        AppointmentResponse response2 = appointmentService.createAppointment(nullSymptomsRequest, "sv001");
        assertThat(response2.getReasonSymptoms()).isNull();
        assertThat(targetShift.getBookedSlots()).isEqualTo(2);
    }

    @Test
    @DisplayName("Đặt lịch hẹn: Chặn khi sinh viên đã có lịch hẹn trùng khung giờ trong ngày (409)")
    void createAppointment_Duplicate_WhenOverlappingInSameDay() {
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(shiftRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(targetShift));
        when(appointmentRepository.existsByStudentIdAndShiftIdAndStatus(10L, 102L, "CONFIRMED")).thenReturn(false);
        when(appointmentRepository.existsOverlappingAppointment(
                10L, futureDate, LocalTime.of(14, 0), LocalTime.of(16, 0), "CONFIRMED")).thenReturn(true);

        CreateAppointmentRequest request = new CreateAppointmentRequest(102L, "Khám tâm lý");
        assertThatThrownBy(() -> appointmentService.createAppointment(request, "sv001"))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("trùng khung giờ trong ngày");

        verify(shiftRepository, never()).save(any());
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Đặt lịch hẹn: Chặn khi sinh viên đặt trùng chính ca khám đó (409)")
    void createAppointment_Duplicate_WhenSameShift() {
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(shiftRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(targetShift));
        when(appointmentRepository.existsByStudentIdAndShiftIdAndStatus(10L, 102L, "CONFIRMED")).thenReturn(true);

        CreateAppointmentRequest request = new CreateAppointmentRequest(102L, "Khám đa khoa");
        assertThatThrownBy(() -> appointmentService.createAppointment(request, "sv001"))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("Sinh viên đã có một lịch hẹn đã xác nhận trong ca khám này");
    }

    @Test
    @DisplayName("Đặt lịch hẹn: Chặn khi ca khám không tồn tại hoặc đã đầy chỗ (FULL hoặc booked_slots >= max_slots)")
    void createAppointment_NotFound_Or_ShiftFull() {
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(shiftRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> appointmentService.createAppointment(new CreateAppointmentRequest(999L, "Khám"), "sv001"))
                .isInstanceOf(ResourceNotFoundException.class);

        when(shiftRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(currentShift));
        assertThatThrownBy(() -> appointmentService.createAppointment(new CreateAppointmentRequest(101L, "Đặt chỗ cuối nhưng đã hết"), "sv001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Ca khám đã đầy chỗ");

        // Status OPEN nhưng bookedSlots >= maxSlots
        targetShift.setStatus(ShiftStatus.OPEN);
        targetShift.setBookedSlots(5);
        targetShift.setMaxSlots(5);
        when(shiftRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(targetShift));
        assertThatThrownBy(() -> appointmentService.createAppointment(new CreateAppointmentRequest(102L, "Đặt chỗ"), "sv001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Ca khám đã đầy chỗ");

        verify(appointmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Đặt lịch hẹn: Chặn khi tài khoản không phải sinh viên hoặc dữ liệu không hợp lệ")
    void createAppointment_Validation_And_AccessDenied() {
        assertThatThrownBy(() -> appointmentService.createAppointment(null, "sv001"))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> appointmentService.createAppointment(new CreateAppointmentRequest(null, "Đau đầu"), "sv001"))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> appointmentService.createAppointment(
                new CreateAppointmentRequest(102L, "a".repeat(1001)), "sv001"))
                .isInstanceOf(BadRequestException.class);

        when(userRepository.findByUsername("bs001")).thenReturn(Optional.of(doctorUser));
        assertThatThrownBy(() -> appointmentService.createAppointment(new CreateAppointmentRequest(102L, "Khám"), "bs001"))
                .isInstanceOf(AccessDeniedException.class);
    }

    // =========================================================================
    // 1. Tests for cancelAppointment
    // =========================================================================

    @Test
    @DisplayName("Hủy lịch hẹn thành công bởi Sinh viên: Ca khám FULL tự động mở lại OPEN")
    void cancelAppointment_Success_ByStudent_ShouldReopenShift() {
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));
        when(shiftRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(currentShift));
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(i -> i.getArgument(0));

        CancelAppointmentRequest request = new CancelAppointmentRequest("Em có lịch thi đột xuất");
        AppointmentResponse response = appointmentService.cancelAppointment(1L, request, "sv001");

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo("CANCELED");
        assertThat(response.getCanceledBy()).isEqualTo("STUDENT");
        assertThat(response.getCancelRescheduleReason()).isEqualTo("Em có lịch thi đột xuất");

        // Ca khám cũ giảm slot từ 5 xuống 4 và mở lại OPEN
        assertThat(currentShift.getBookedSlots()).isEqualTo(4);
        assertThat(currentShift.getStatus()).isEqualTo(ShiftStatus.OPEN);
        verify(shiftRepository).save(currentShift);
        verify(appointmentRepository).save(appointment);
        verify(notificationDispatchService).notifyAppointmentCanceled(appointment, "STUDENT", "Em có lịch thi đột xuất");
    }

    @Test
    @DisplayName("Hủy lịch hẹn thành công bởi Bác sĩ phụ trách ca khám: canceledBy là DOCTOR")
    void cancelAppointment_Success_ByDoctor() {
        when(userRepository.findByUsername("bs001")).thenReturn(Optional.of(doctorUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));
        when(shiftRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(currentShift));
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(i -> i.getArgument(0));

        CancelAppointmentRequest request = new CancelAppointmentRequest("Bác sĩ có ca phẫu thuật khẩn cấp");
        AppointmentResponse response = appointmentService.cancelAppointment(1L, request, "bs001");

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo("CANCELED");
        assertThat(response.getCanceledBy()).isEqualTo("DOCTOR");
        verify(notificationDispatchService).notifyAppointmentCanceled(
                appointment, "DOCTOR", "Bác sĩ có ca phẫu thuật khẩn cấp");
    }

    @Test
    @DisplayName("Hủy lịch hẹn thành công bởi Phòng CTSV (BAN_QUAN_LY): canceledBy là MANAGER và mở lại ca OPEN")
    void cancelAppointment_Success_ByManager() {
        when(userRepository.findByUsername("admin01")).thenReturn(Optional.of(adminUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));
        when(shiftRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(currentShift));
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(i -> i.getArgument(0));

        CancelAppointmentRequest request = new CancelAppointmentRequest("Phòng CTSV điều chỉnh lịch");
        AppointmentResponse response = appointmentService.cancelAppointment(1L, request, "admin01");

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo("CANCELED");
        assertThat(response.getCanceledBy()).isEqualTo("MANAGER");
        assertThat(response.getCancelRescheduleReason()).isEqualTo("Phòng CTSV điều chỉnh lịch");
        assertThat(currentShift.getBookedSlots()).isEqualTo(4);
        assertThat(currentShift.getStatus()).isEqualTo(ShiftStatus.OPEN);
        verify(shiftRepository).save(currentShift);
        verify(appointmentRepository).save(appointment);
        verify(notificationDispatchService).notifyAppointmentCanceled(
                appointment, "MANAGER", "Phòng CTSV điều chỉnh lịch");
    }

    @Test
    @DisplayName("Hủy lịch hẹn: Chặn khi Bác sĩ không phải người phụ trách ca khám của lịch hẹn")
    void cancelAppointment_AccessDenied_WhenDoctorNotAssignedToShift() {
        when(userRepository.findByUsername("bs002")).thenReturn(Optional.of(otherDoctorUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));

        CancelAppointmentRequest request = new CancelAppointmentRequest("Hủy nhầm ca của bác sĩ khác");
        assertThatThrownBy(() -> appointmentService.cancelAppointment(1L, request, "bs002"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Bác sĩ chỉ được phép hủy lịch hẹn thuộc ca khám do mình phụ trách");

        verify(shiftRepository, never()).findByIdForUpdate(any());
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Hủy lịch hẹn: Lỗi khi lý do rỗng hoặc request null")
    void cancelAppointment_BadRequest_WhenReasonBlank() {
        assertThatThrownBy(() -> appointmentService.cancelAppointment(1L, null, "sv001"))
                .isInstanceOf(BadRequestException.class);

        CancelAppointmentRequest blankReq = new CancelAppointmentRequest("   ");
        assertThatThrownBy(() -> appointmentService.cancelAppointment(1L, blankReq, "sv001"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Hủy lịch hẹn: Lỗi khi không tìm thấy lịch hẹn")
    void cancelAppointment_NotFound() {
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(appointmentRepository.findByIdWithDetails(999L)).thenReturn(Optional.empty());

        CancelAppointmentRequest request = new CancelAppointmentRequest("Lý do");
        assertThatThrownBy(() -> appointmentService.cancelAppointment(999L, request, "sv001"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Hủy lịch hẹn: Sinh viên không được hủy lịch người khác")
    void cancelAppointment_AccessDenied_WhenCancelingOthersAppointment() {
        when(userRepository.findByUsername("sv002")).thenReturn(Optional.of(otherStudentUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));

        CancelAppointmentRequest request = new CancelAppointmentRequest("Lý do");
        assertThatThrownBy(() -> appointmentService.cancelAppointment(1L, request, "sv002"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Hủy lịch hẹn: Lỗi khi lịch hẹn không ở trạng thái CONFIRMED")
    void cancelAppointment_BadRequest_WhenStatusNotConfirmed() {
        appointment.setStatus("CANCELED");
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));

        CancelAppointmentRequest request = new CancelAppointmentRequest("Lý do");
        assertThatThrownBy(() -> appointmentService.cancelAppointment(1L, request, "sv001"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Hủy lịch hẹn: Lỗi khi ca khám đã kết thúc hoặc trong quá khứ")
    void cancelAppointment_BadRequest_WhenShiftEndedOrPast() {
        currentShift.setStatus(ShiftStatus.ENDED);
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));
        when(shiftRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(currentShift));

        CancelAppointmentRequest request = new CancelAppointmentRequest("Lý do");
        assertThatThrownBy(() -> appointmentService.cancelAppointment(1L, request, "sv001"))
                .isInstanceOf(BadRequestException.class);
    }

    // =========================================================================
    // 2. Tests for rescheduleAppointment
    // =========================================================================

    @Test
    @DisplayName("Dời lịch hẹn thành công: hoàn trả ca cũ (FULL -> OPEN) và trừ ca mới (đầy -> FULL)")
    void rescheduleAppointment_Success() {
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));
        when(shiftRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(currentShift));
        when(shiftRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(targetShift));
        when(appointmentRepository.existsByStudentIdAndShiftIdAndStatus(10L, 102L, "CONFIRMED")).thenReturn(false);
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(i -> i.getArgument(0));

        RescheduleAppointmentRequest request = new RescheduleAppointmentRequest(102L, "Dời sang buổi chiều cho tiện việc học");
        AppointmentResponse response = appointmentService.rescheduleAppointment(1L, request, "sv001");

        assertThat(response).isNotNull();
        assertThat(response.getShiftId()).isEqualTo(102L);
        assertThat(response.getCanceledBy()).isEqualTo("STUDENT");

        // Ca cũ: 5 -> 4 (FULL -> OPEN)
        assertThat(currentShift.getBookedSlots()).isEqualTo(4);
        assertThat(currentShift.getStatus()).isEqualTo(ShiftStatus.OPEN);

        // Ca mới: 4 -> 5 (OPEN -> FULL)
        assertThat(targetShift.getBookedSlots()).isEqualTo(5);
        assertThat(targetShift.getStatus()).isEqualTo(ShiftStatus.FULL);

        verify(shiftRepository).save(currentShift);
        verify(shiftRepository).save(targetShift);
        verify(notificationDispatchService).notifyAppointmentRescheduled(
                appointment, currentShift, "STUDENT", "Dời sang buổi chiều cho tiện việc học");
    }

    @Test
    @DisplayName("Dời lịch hẹn thành công bởi Bác sĩ phụ trách: ca mới chưa đầy vẫn giữ trạng thái OPEN")
    void rescheduleAppointment_Success_ByDoctor() {
        targetShift.setBookedSlots(2);
        targetShift.setMaxSlots(5);

        when(userRepository.findByUsername("bs001")).thenReturn(Optional.of(doctorUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));
        when(shiftRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(currentShift));
        when(shiftRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(targetShift));
        when(appointmentRepository.existsByStudentIdAndShiftIdAndStatus(10L, 102L, "CONFIRMED")).thenReturn(false);
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(i -> i.getArgument(0));

        RescheduleAppointmentRequest request = new RescheduleAppointmentRequest(102L, "Bác sĩ đổi lịch");
        AppointmentResponse response = appointmentService.rescheduleAppointment(1L, request, "bs001");

        assertThat(response.getCanceledBy()).isEqualTo("DOCTOR");
        assertThat(targetShift.getBookedSlots()).isEqualTo(3);
        assertThat(targetShift.getStatus()).isEqualTo(ShiftStatus.OPEN);
        verify(notificationDispatchService).notifyAppointmentRescheduled(
                appointment, currentShift, "DOCTOR", "Bác sĩ đổi lịch");
    }

    @Test
    @DisplayName("Dời lịch hẹn: Chặn khi Bác sĩ không phải người phụ trách ca khám hiện tại")
    void rescheduleAppointment_AccessDenied_WhenDoctorNotAssignedToShift() {
        when(userRepository.findByUsername("bs002")).thenReturn(Optional.of(otherDoctorUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));

        RescheduleAppointmentRequest request = new RescheduleAppointmentRequest(102L, "Dời ca của bác sĩ khác");
        assertThatThrownBy(() -> appointmentService.rescheduleAppointment(1L, request, "bs002"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Bác sĩ chỉ được phép dời lịch hẹn thuộc ca khám do mình phụ trách");

        verify(shiftRepository, never()).findByIdForUpdate(any());
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Dời lịch hẹn: Chặn khi Bác sĩ cố tình dời sang ca trực của Bác sĩ khác")
    void rescheduleAppointment_AccessDenied_WhenDoctorMovesToAnotherDoctorsShift() {
        com.unicare.domain.entity.MedicalStaff otherStaff = new com.unicare.domain.entity.MedicalStaff();
        otherStaff.setId(otherDoctorUser.getId());
        otherStaff.setUser(otherDoctorUser);
        targetShift.setStaff(otherStaff);

        when(userRepository.findByUsername("bs001")).thenReturn(Optional.of(doctorUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));
        when(shiftRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(currentShift));
        when(shiftRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(targetShift));

        RescheduleAppointmentRequest request = new RescheduleAppointmentRequest(102L, "Thử dời sang ca bác sĩ B");
        assertThatThrownBy(() -> appointmentService.rescheduleAppointment(1L, request, "bs001"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("chính mình phụ trách");

        verify(appointmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Dời lịch hẹn: Lỗi validation khi request null hoặc thiếu ca mới hoặc lý do rỗng")
    void rescheduleAppointment_BadRequest_WhenInvalidRequest() {
        assertThatThrownBy(() -> appointmentService.rescheduleAppointment(1L, null, "sv001"))
                .isInstanceOf(BadRequestException.class);

        RescheduleAppointmentRequest noShiftId = new RescheduleAppointmentRequest(null, "Lý do");
        assertThatThrownBy(() -> appointmentService.rescheduleAppointment(1L, noShiftId, "sv001"))
                .isInstanceOf(BadRequestException.class);

        RescheduleAppointmentRequest blankReason = new RescheduleAppointmentRequest(102L, "  ");
        assertThatThrownBy(() -> appointmentService.rescheduleAppointment(1L, blankReason, "sv001"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Dời lịch hẹn: Lỗi khi chọn ca mới trùng với ca khám hiện tại")
    void rescheduleAppointment_BadRequest_WhenSameShift() {
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));

        RescheduleAppointmentRequest request = new RescheduleAppointmentRequest(101L, "Trùng ca");
        assertThatThrownBy(() -> appointmentService.rescheduleAppointment(1L, request, "sv001"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Dời lịch hẹn: Lỗi khi ca khám mới khác loại hình dịch vụ")
    void rescheduleAppointment_BadRequest_WhenDifferentShiftType() {
        targetShift.setShiftType(ServiceType.TU_VAN_TAM_LY);

        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));
        when(shiftRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(currentShift));
        when(shiftRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(targetShift));

        RescheduleAppointmentRequest request = new RescheduleAppointmentRequest(102L, "Đổi loại khám");
        assertThatThrownBy(() -> appointmentService.rescheduleAppointment(1L, request, "sv001"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Dời lịch hẹn: Lỗi khi ca khám mới đã đầy chỗ hoặc đã kết thúc")
    void rescheduleAppointment_BadRequest_WhenNewShiftFullOrEnded() {
        targetShift.setStatus(ShiftStatus.FULL);
        targetShift.setBookedSlots(5);

        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));
        when(shiftRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(currentShift));
        when(shiftRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(targetShift));

        RescheduleAppointmentRequest request = new RescheduleAppointmentRequest(102L, "Dời ca đầy");
        assertThatThrownBy(() -> appointmentService.rescheduleAppointment(1L, request, "sv001"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Dời lịch hẹn: Lỗi khi sinh viên đã có lịch CONFIRMED trong ca mới")
    void rescheduleAppointment_Duplicate_WhenAlreadyBookedInTargetShift() {
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));
        when(shiftRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(currentShift));
        when(shiftRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(targetShift));
        when(appointmentRepository.existsByStudentIdAndShiftIdAndStatus(10L, 102L, "CONFIRMED")).thenReturn(true);

        RescheduleAppointmentRequest request = new RescheduleAppointmentRequest(102L, "Trùng ca mới");
        assertThatThrownBy(() -> appointmentService.rescheduleAppointment(1L, request, "sv001"))
                .isInstanceOf(DuplicateResourceException.class);
    }

    // =========================================================================
    // 3. Tests for getStudentAppointments, getDoctorAppointments & getAppointmentById
    // =========================================================================

    @Test
    @DisplayName("Lấy danh sách lịch hẹn của sinh viên: hỗ trợ cả có lọc và không lọc status")
    void getStudentAppointments_Success() {
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(appointmentRepository.findByStudentIdWithDetails(10L)).thenReturn(List.of(appointment));
        when(appointmentRepository.findByStudentIdAndStatusWithDetails(10L, "CONFIRMED")).thenReturn(List.of(appointment));

        List<AppointmentResponse> allList = appointmentService.getStudentAppointments("sv001", null);
        assertThat(allList).hasSize(1);

        List<AppointmentResponse> filteredList = appointmentService.getStudentAppointments("sv001", "CONFIRMED");
        assertThat(filteredList).hasSize(1);
    }

    @Test
    @DisplayName("Lấy danh sách lịch hẹn của sinh viên: Chặn truy cập khi người dùng không phải sinh viên")
    void getStudentAppointments_AccessDenied_WhenNotStudent() {
        when(userRepository.findByUsername("bs001")).thenReturn(Optional.of(doctorUser));

        assertThatThrownBy(() -> appointmentService.getStudentAppointments("bs001", null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Lấy danh sách lịch hẹn của Bác sĩ: lọc theo ngày, loại dịch vụ, trạng thái và trả về thông tin SV + triệu chứng")
    void getDoctorAppointments_Success_WithFilters() {
        when(userRepository.findByUsername("bs001")).thenReturn(Optional.of(doctorUser));
        when(appointmentRepository.searchByStaffIdWithDetails(20L, null, null, ""))
                .thenReturn(List.of(appointment));
        when(appointmentRepository.searchByStaffIdWithDetails(20L, futureDate, ServiceType.KHAM_DA_KHOA, "CONFIRMED"))
                .thenReturn(List.of(appointment));
        when(appointmentRepository.searchByStaffIdWithDetails(20L, futureDate, null, ""))
                .thenReturn(List.of(appointment));

        // Không truyền bộ lọc
        List<AppointmentResponse> all = appointmentService.getDoctorAppointments("bs001", null, null, null);
        assertThat(all).hasSize(1);
        assertThat(all.get(0).getStudentName()).isEqualTo("Nguyễn Văn Sinh Viên");
        assertThat(all.get(0).getStudentCode()).isEqualTo("SV20260001");
        assertThat(all.get(0).getReasonSymptoms()).isEqualTo("Đau bụng sốt nhẹ");

        // Khớp tất cả bộ lọc (date, serviceType, status)
        List<AppointmentResponse> matched = appointmentService.getDoctorAppointments(
                "bs001", futureDate, ServiceType.KHAM_DA_KHOA, "CONFIRMED");
        assertThat(matched).hasSize(1);

        // Truyền status = ALL hoặc chuỗi rỗng
        assertThat(appointmentService.getDoctorAppointments("bs001", futureDate, null, "ALL")).hasSize(1);
        assertThat(appointmentService.getDoctorAppointments("bs001", null, null, "   ")).hasSize(1);

        // Không khớp ngày
        assertThat(appointmentService.getDoctorAppointments(
                "bs001", futureDate.plusDays(5), null, null)).isEmpty();

        // Không khớp dịch vụ
        assertThat(appointmentService.getDoctorAppointments(
                "bs001", null, ServiceType.TU_VAN_TAM_LY, null)).isEmpty();

        // Không khớp trạng thái
        assertThat(appointmentService.getDoctorAppointments(
                "bs001", null, null, "CANCELED")).isEmpty();
    }

    @Test
    @DisplayName("Lấy danh sách lịch hẹn của Bác sĩ: Chặn truy cập khi người dùng không phải Bác sĩ")
    void getDoctorAppointments_AccessDenied_WhenNotDoctor() {
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));

        assertThatThrownBy(() -> appointmentService.getDoctorAppointments("sv001", null, null, null))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Chỉ tài khoản Bác sĩ / Nhân viên y tế mới có quyền tra cứu");
    }

    @Test
    @DisplayName("Lấy chi tiết lịch hẹn: Thành công cho chính chủ / bác sĩ phụ trách và chặn người khác")
    void getAppointmentById_Success_And_Errors() {
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));

        AppointmentResponse response = appointmentService.getAppointmentById(1L, "sv001");
        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);

        // Bác sĩ phụ trách xem -> Thành công
        when(userRepository.findByUsername("bs001")).thenReturn(Optional.of(doctorUser));
        AppointmentResponse docResponse = appointmentService.getAppointmentById(1L, "bs001");
        assertThat(docResponse.getId()).isEqualTo(1L);

        // Bác sĩ khác ca xem -> AccessDeniedException
        when(userRepository.findByUsername("bs002")).thenReturn(Optional.of(otherDoctorUser));
        assertThatThrownBy(() -> appointmentService.getAppointmentById(1L, "bs002"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Bác sĩ chỉ được phép xem thông tin lịch hẹn thuộc ca khám do mình phụ trách");

        // Sinh viên khác xem -> AccessDeniedException
        when(userRepository.findByUsername("sv002")).thenReturn(Optional.of(otherStudentUser));
        assertThatThrownBy(() -> appointmentService.getAppointmentById(1L, "sv002"))
                .isInstanceOf(AccessDeniedException.class);

        // Phòng CTSV (BAN_QUAN_LY) xem chi tiết lịch hẹn -> Thành công (không ẩn danh)
        when(userRepository.findByUsername("admin01")).thenReturn(Optional.of(adminUser));
        AppointmentResponse adminResponse = appointmentService.getAppointmentById(1L, "admin01");
        assertThat(adminResponse.getId()).isEqualTo(1L);
        assertThat(adminResponse.getStudentCode()).isEqualTo("SV20260001");
    }

    @Test
    @DisplayName("Dời lịch hẹn thành công bởi Phòng CTSV (BAN_QUAN_LY): canceledBy là MANAGER và cập nhật slot 2 ca")
    void rescheduleAppointment_Success_ByManager() {
        when(userRepository.findByUsername("admin01")).thenReturn(Optional.of(adminUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));
        when(shiftRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(currentShift));
        when(shiftRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(targetShift));
        when(appointmentRepository.existsByStudentIdAndShiftIdAndStatus(10L, 102L, "CONFIRMED")).thenReturn(false);
        when(appointmentRepository.existsOverlappingAppointmentExcludingId(
                10L, 1L, futureDate, LocalTime.of(14, 0), LocalTime.of(16, 0), "CONFIRMED"
        )).thenReturn(false);
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(i -> i.getArgument(0));

        RescheduleAppointmentRequest request = new RescheduleAppointmentRequest(102L, "Phòng CTSV dời lịch");
        AppointmentResponse response = appointmentService.rescheduleAppointment(1L, request, "admin01");

        assertThat(response.getShiftId()).isEqualTo(102L);
        assertThat(response.getCanceledBy()).isEqualTo("MANAGER");
        assertThat(appointment.getIsReminded()).isFalse();
        assertThat(currentShift.getBookedSlots()).isEqualTo(4);
        assertThat(currentShift.getStatus()).isEqualTo(ShiftStatus.OPEN);
        assertThat(targetShift.getBookedSlots()).isEqualTo(5);
        assertThat(targetShift.getStatus()).isEqualTo(ShiftStatus.FULL);
        verify(shiftRepository).save(currentShift);
        verify(shiftRepository).save(targetShift);
        verify(appointmentRepository).save(appointment);
        verify(notificationDispatchService).notifyAppointmentRescheduled(
                appointment, currentShift, "MANAGER", "Phòng CTSV dời lịch");
    }

    @Test
    @DisplayName("Dời lịch hẹn: Chặn khi trùng khung giờ trong ngày (09:00-09:30 vs 09:15-09:45) và cho phép ca nối tiếp (09:30-10:00)")
    void rescheduleAppointment_OverlappingTimeCheck_And_AdjacentAllowed() {
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));
        when(shiftRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(currentShift));

        // 1. Ca mới 09:15 - 09:45 bị trùng giờ với lịch hẹn 09:00 - 09:30 đã có của sinh viên
        Shift overlappingShift = Shift.builder()
                .id(103L)
                .staff(currentShift.getStaff())
                .shiftDate(futureDate)
                .startTime(LocalTime.of(9, 15))
                .endTime(LocalTime.of(9, 45))
                .shiftType(ServiceType.KHAM_DA_KHOA)
                .maxSlots(5)
                .bookedSlots(1)
                .status(ShiftStatus.OPEN)
                .build();
        when(shiftRepository.findByIdForUpdate(103L)).thenReturn(Optional.of(overlappingShift));
        when(appointmentRepository.existsByStudentIdAndShiftIdAndStatus(10L, 103L, "CONFIRMED")).thenReturn(false);
        when(appointmentRepository.existsOverlappingAppointmentExcludingId(
                10L, 1L, futureDate, LocalTime.of(9, 15), LocalTime.of(9, 45), "CONFIRMED"
        )).thenReturn(true);

        RescheduleAppointmentRequest overlapReq = new RescheduleAppointmentRequest(103L, "Dời sang 09:15");
        assertThatThrownBy(() -> appointmentService.rescheduleAppointment(1L, overlapReq, "sv001"))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("trùng khung giờ trong ngày");

        // 2. Ca mới bắt đầu đúng 09:30 (09:30 - 10:00) ngay sau ca 09:00 - 09:30 -> HỢP LỆ
        Shift adjacentShift = Shift.builder()
                .id(104L)
                .staff(currentShift.getStaff())
                .shiftDate(futureDate)
                .startTime(LocalTime.of(9, 30))
                .endTime(LocalTime.of(10, 0))
                .shiftType(ServiceType.KHAM_DA_KHOA)
                .maxSlots(5)
                .bookedSlots(1)
                .status(ShiftStatus.OPEN)
                .build();
        when(shiftRepository.findByIdForUpdate(104L)).thenReturn(Optional.of(adjacentShift));
        when(appointmentRepository.existsByStudentIdAndShiftIdAndStatus(10L, 104L, "CONFIRMED")).thenReturn(false);
        when(appointmentRepository.existsOverlappingAppointmentExcludingId(
                10L, 1L, futureDate, LocalTime.of(9, 30), LocalTime.of(10, 0), "CONFIRMED"
        )).thenReturn(false);
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(i -> i.getArgument(0));

        RescheduleAppointmentRequest adjacentReq = new RescheduleAppointmentRequest(104L, "Dời sang ca 09:30 nối tiếp");
        AppointmentResponse response = appointmentService.rescheduleAppointment(1L, adjacentReq, "sv001");
        assertThat(response.getShiftId()).isEqualTo(104L);
    }

    @Test
    @DisplayName("GET /api/admin/appointments: Phòng CTSV lọc đa tiêu chí toàn trường thành công, chặn non-BAN_QUAN_LY")
    void getAdminAppointments_MultiCriteriaFiltering_And_Security() {
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        assertThatThrownBy(() -> appointmentService.getAdminAppointments("sv001", null, null, null, null, null, null))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Phòng CTSV");

        when(userRepository.findByUsername("admin01")).thenReturn(Optional.of(adminUser));

        // Danh sách rỗng / null
        when(appointmentRepository.searchForAdminWithDetails("", null, null, null, null, "")).thenReturn(null);
        assertThat(appointmentService.getAdminAppointments("admin01", null, null, null, null, null, null)).isEmpty();
        when(appointmentRepository.searchForAdminWithDetails("", null, null, null, null, "")).thenReturn(List.of());
        assertThat(appointmentService.getAdminAppointments("admin01", null, null, null, null, null, "ALL")).isEmpty();

        com.unicare.domain.entity.Faculty faculty = new com.unicare.domain.entity.Faculty(1, "CNPM", "Công nghệ Phần mềm");
        com.unicare.domain.entity.AcademicClass academicClass = new com.unicare.domain.entity.AcademicClass(
                10, "SE104.O11", "Kỹ thuật phần mềm K19", "K19", faculty
        );
        appointment.getStudent().setAcademicClass(academicClass);

        when(appointmentRepository.searchForAdminWithDetails(
                "LH26", currentShift.getStaff().getId(), 1, futureDate, currentShift.getStartTime(), "CONFIRMED"))
                .thenReturn(List.of(appointment));
        when(appointmentRepository.searchForAdminWithDetails("SV20260001", null, null, null, null, ""))
                .thenReturn(List.of(appointment));
        when(appointmentRepository.searchForAdminWithDetails(studentUser.getFullName(), null, null, null, null, ""))
                .thenReturn(List.of(appointment));

        // 1. Lọc đầy đủ keyword (theo mã lịch, MSSV, họ tên), doctorId, facultyId, date, startTime, status
        List<AppointmentResponse> byCode = appointmentService.getAdminAppointments(
                "admin01", "LH26", currentShift.getStaff().getId(), 1, futureDate, currentShift.getStartTime(), "CONFIRMED"
        );
        assertThat(byCode).hasSize(1);
        assertThat(byCode.get(0).getFacultyId()).isEqualTo(1);
        assertThat(byCode.get(0).getFacultyName()).isEqualTo("Công nghệ Phần mềm");
        assertThat(byCode.get(0).getClassCode()).isEqualTo("SE104.O11");

        List<AppointmentResponse> byStudentCode = appointmentService.getAdminAppointments(
                "admin01", "SV20260001", null, null, null, null, "ALL"
        );
        assertThat(byStudentCode).hasSize(1);

        List<AppointmentResponse> byFullName = appointmentService.getAdminAppointments(
                "admin01", studentUser.getFullName(), null, null, null, null, "   "
        );
        assertThat(byFullName).hasSize(1);

        // 2. Các bộ lọc không khớp trả về rỗng an toàn (bao phủ nhánh null student/shift/faculty)
        assertThat(appointmentService.getAdminAppointments("admin01", "KHONG_TON_TAI", null, null, null, null, null)).isEmpty();
        assertThat(appointmentService.getAdminAppointments("admin01", null, 999L, null, null, null, null)).isEmpty();
        assertThat(appointmentService.getAdminAppointments("admin01", null, null, 999, null, null, null)).isEmpty();
        assertThat(appointmentService.getAdminAppointments("admin01", null, null, null, futureDate.plusDays(30), null, null)).isEmpty();
        assertThat(appointmentService.getAdminAppointments("admin01", null, null, null, null, LocalTime.of(23, 0), null)).isEmpty();
        assertThat(appointmentService.getAdminAppointments("admin01", null, null, null, null, null, "COMPLETED")).isEmpty();
    }

    @Test
    @DisplayName("Đặt lịch hẹn sát giờ (<= 2 giờ): gửi nhắc lịch 2h ngay lập tức và đánh dấu isReminded = true")
    void createAppointment_Within2Hours_SendsImmediateReminderAndMarksReminded() {
        LocalDateTime nearStart = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusMinutes(45);
        LocalTime nearEndTime = nearStart.toLocalTime().isAfter(LocalTime.of(23, 29))
                ? LocalTime.of(23, 59)
                : nearStart.toLocalTime().plusMinutes(30);

        Shift nearShift = Shift.builder()
                .id(103L)
                .staff(medicalStaff)
                .shiftDate(nearStart.toLocalDate())
                .startTime(nearStart.toLocalTime())
                .endTime(nearEndTime)
                .shiftType(ServiceType.TU_VAN_TAM_LY)
                .room("P103")
                .maxSlots(1)
                .bookedSlots(0)
                .status(ShiftStatus.OPEN)
                .build();

        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(shiftRepository.findByIdForUpdate(103L)).thenReturn(Optional.of(nearShift));
        when(appointmentRepository.existsByStudentIdAndShiftIdAndStatus(10L, 103L, "CONFIRMED")).thenReturn(false);
        when(appointmentRepository.existsOverlappingAppointment(
                10L, nearShift.getShiftDate(), nearShift.getStartTime(), nearShift.getEndTime(), "CONFIRMED")).thenReturn(false);
        when(appointmentRepository.findByAppointmentCode(anyString())).thenReturn(Optional.empty());
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            if (a.getId() == null) {
                a.setId(55L);
            }
            return a;
        });

        AppointmentResponse response = appointmentService.createAppointment(
                new CreateAppointmentRequest(103L, "Cần tư vấn gấp"), "sv001");

        assertThat(response.getId()).isEqualTo(55L);
        assertThat(response.getIsReminded()).isTrue();
        verify(notificationDispatchService).notifyAppointmentBooked(any(Appointment.class));
        verify(notificationDispatchService).notifyAppointmentReminder2Hours(any(Appointment.class));
        verify(appointmentRepository, times(2)).save(any(Appointment.class));
    }

    @Test
    @DisplayName("Dời lịch hẹn sang ca sát giờ (<= 2 giờ): gửi nhắc lịch 2h ngay lập tức và đánh dấu isReminded = true")
    void rescheduleAppointment_Within2Hours_SendsImmediateReminderAndMarksReminded() {
        LocalDateTime nearStart = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusMinutes(40);
        LocalTime nearEndTime = nearStart.toLocalTime().isAfter(LocalTime.of(23, 29))
                ? LocalTime.of(23, 59)
                : nearStart.toLocalTime().plusMinutes(30);

        Shift nearTargetShift = Shift.builder()
                .id(104L)
                .staff(medicalStaff)
                .shiftDate(nearStart.toLocalDate())
                .startTime(nearStart.toLocalTime())
                .endTime(nearEndTime)
                .shiftType(ServiceType.KHAM_DA_KHOA)
                .room("P104")
                .maxSlots(2)
                .bookedSlots(0)
                .status(ShiftStatus.OPEN)
                .build();

        appointment.setIsReminded(true);
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(appointmentRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(appointment));
        when(shiftRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(currentShift));
        when(shiftRepository.findByIdForUpdate(104L)).thenReturn(Optional.of(nearTargetShift));
        when(appointmentRepository.existsByStudentIdAndShiftIdAndStatus(10L, 104L, "CONFIRMED")).thenReturn(false);
        when(appointmentRepository.existsOverlappingAppointmentExcludingId(
                10L, 1L, nearTargetShift.getShiftDate(), nearTargetShift.getStartTime(), nearTargetShift.getEndTime(), "CONFIRMED"))
                .thenReturn(false);
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponse response = appointmentService.rescheduleAppointment(
                1L, new RescheduleAppointmentRequest(104L, "Đổi sang ca sớm hơn"), "sv001");

        assertThat(response.getShiftId()).isEqualTo(104L);
        assertThat(response.getIsReminded()).isTrue();
        verify(notificationDispatchService).notifyAppointmentRescheduled(any(Appointment.class), eq(currentShift), eq("STUDENT"), eq("Đổi sang ca sớm hơn"));
        verify(notificationDispatchService).notifyAppointmentReminder2Hours(any(Appointment.class));
        verify(appointmentRepository, times(2)).save(any(Appointment.class));
    }

    @Test
    @DisplayName("AI Risk Flags: Nạp cờ cảnh báo bằng 1 batch query cho Chuyên gia & CTSV, giữ null ở phía Sinh viên")
    void appointmentRiskFlags_BatchForDoctorAndAdmin_NullForStudent() {
        Dass21ResultRepository dassRepo = org.mockito.Mockito.mock(Dass21ResultRepository.class);
        AppointmentServiceImpl serviceWithDass = new AppointmentServiceImpl(
                appointmentRepository, shiftRepository, userRepository, notificationDispatchService, dassRepo);

        User student2User = new User("sv002", "pwd", "Trần Thị B", Role.SINH_VIEN, UserStatus.ACTIVE);
        student2User.setId(11L);
        Student student2 = Student.builder().id(11L).user(student2User).studentCode("SV002").build();
        Appointment appt2 = Appointment.builder()
                .id(2L)
                .appointmentCode("LH2612180002")
                .student(student2)
                .shift(currentShift)
                .status("CONFIRMED")
                .build();

        Dass21AiAnalysis urgentAnalysis = Dass21AiAnalysis.builder()
                .recommendationLevel("URGENT")
                .riskFlags("[\"Biểu hiện tuyệt vọng kéo dài\",\"Rối loạn giấc ngủ nặng\"]")
                .build();
        Dass21Result latestStudent1 = Dass21Result.builder()
                .id(90L)
                .student(student)
                .depressionLevel("Nặng")
                .anxietyLevel("Vừa")
                .stressLevel("Nhẹ")
                .aiAnalysis(urgentAnalysis)
                .build();
        Dass21Result olderStudent1 = Dass21Result.builder()
                .id(80L)
                .student(student)
                .depressionLevel("Bình thường")
                .anxietyLevel("Bình thường")
                .stressLevel("Bình thường")
                .build();

        when(userRepository.findByUsername("bs001")).thenReturn(Optional.of(doctorUser));
        when(appointmentRepository.searchByStaffIdWithDetails(20L, null, null, "")).thenReturn(List.of(appointment, appt2));
        when(dassRepo.findAllByStudentIdInWithAnalysisOrderByTestDateDesc(List.of(10L, 11L)))
                .thenReturn(List.of(latestStudent1, olderStudent1));

        List<AppointmentResponse> doctorList = serviceWithDass.getDoctorAppointments("bs001", null, null, null);
        assertThat(doctorList).hasSize(2);
        assertThat(doctorList.get(0).getHasRiskFlag()).isTrue();
        assertThat(doctorList.get(0).getLatestRiskFlags())
                .containsExactly("Biểu hiện tuyệt vọng kéo dài", "Rối loạn giấc ngủ nặng");
        assertThat(doctorList.get(0).getLatestRecommendationLevel()).isEqualTo("URGENT");
        assertThat(doctorList.get(1).getHasRiskFlag()).isFalse();
        assertThat(doctorList.get(1).getLatestRiskFlags()).isEmpty();
        assertThat(doctorList.get(1).getLatestRecommendationLevel()).isNull();

        // CTSV cũng nhận được cờ cảnh báo (gồm cả trường hợp DASS-21 Nặng chưa có aiAnalysis)
        Dass21Result severeNoAi = Dass21Result.builder()
                .id(95L)
                .student(student2)
                .depressionLevel("Bình thường")
                .anxietyLevel("Rất nặng")
                .stressLevel("Bình thường")
                .aiAnalysis(null)
                .build();
        when(userRepository.findByUsername("admin01")).thenReturn(Optional.of(adminUser));
        when(appointmentRepository.searchForAdminWithDetails("", null, null, null, null, "")).thenReturn(List.of(appt2));
        when(dassRepo.findAllByStudentIdInWithAnalysisOrderByTestDateDesc(List.of(11L)))
                .thenReturn(List.of(severeNoAi));

        List<AppointmentResponse> adminList = serviceWithDass.getAdminAppointments(
                "admin01", null, null, null, null, null, null);
        assertThat(adminList).hasSize(1);
        assertThat(adminList.get(0).getHasRiskFlag()).isTrue();
        assertThat(adminList.get(0).getLatestRiskFlags()).isEmpty();

        // Sinh viên (getStudentAppointments) luôn giữ null cả 3 trường cờ cảnh báo
        when(userRepository.findByUsername("sv001")).thenReturn(Optional.of(studentUser));
        when(appointmentRepository.findByStudentIdWithDetails(10L)).thenReturn(List.of(appointment));
        List<AppointmentResponse> studentList = serviceWithDass.getStudentAppointments("sv001", null);
        assertThat(studentList).hasSize(1);
        assertThat(studentList.get(0).getHasRiskFlag()).isNull();
        assertThat(studentList.get(0).getLatestRiskFlags()).isNull();
        assertThat(studentList.get(0).getLatestRecommendationLevel()).isNull();
    }
}
