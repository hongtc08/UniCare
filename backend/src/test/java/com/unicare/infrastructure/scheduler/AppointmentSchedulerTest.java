package com.unicare.infrastructure.scheduler;

import com.unicare.application.service.NotificationDispatchService;
import com.unicare.domain.entity.Appointment;
import com.unicare.domain.entity.MedicalStaff;
import com.unicare.domain.entity.Shift;
import com.unicare.domain.entity.Student;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.ServiceType;
import com.unicare.domain.enums.ShiftStatus;
import com.unicare.domain.enums.UserStatus;
import com.unicare.domain.repository.AppointmentRepository;
import com.unicare.domain.repository.MedicalCheckupRepository;
import com.unicare.domain.repository.ShiftRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppointmentSchedulerTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private ShiftRepository shiftRepository;

    @Mock
    private MedicalCheckupRepository medicalCheckupRepository;

    @Mock
    private NotificationDispatchService notificationDispatchService;

    private Student student;
    private MedicalStaff staff;

    @BeforeEach
    void setUp() {
        User studentUser = User.builder()
                .id(10L)
                .username("sv001")
                .fullName("Sinh Viên A")
                .role(Role.SINH_VIEN)
                .status(UserStatus.ACTIVE)
                .build();
        student = Student.builder()
                .id(10L)
                .user(studentUser)
                .studentCode("SV001")
                .build();

        User staffUser = User.builder()
                .id(20L)
                .username("cg001")
                .fullName("Chuyên Gia A")
                .role(Role.NHAN_VIEN_Y_TE)
                .status(UserStatus.ACTIVE)
                .build();
        staff = MedicalStaff.builder()
                .id(20L)
                .user(staffUser)
                .staffCode("CG001")
                .title("CHUYEN_GIA_TAM_LY")
                .specialty("TAM_LY")
                .build();
    }

    private AppointmentScheduler createSchedulerAt(LocalDateTime fixedNow) {
        Clock fixedClock = Clock.fixed(fixedNow.atZone(VN_ZONE).toInstant(), VN_ZONE);
        return new AppointmentScheduler(
                appointmentRepository,
                shiftRepository,
                medicalCheckupRepository,
                notificationDispatchService,
                fixedClock
        );
    }

    private Shift buildShift(Long id, LocalDate date, LocalTime start, LocalTime end, ShiftStatus status) {
        return Shift.builder()
                .id(id)
                .staff(staff)
                .shiftDate(date)
                .startTime(start)
                .endTime(end)
                .shiftType(ServiceType.TU_VAN_TAM_LY)
                .maxSlots(1)
                .bookedSlots(1)
                .status(status)
                .build();
    }

    private Appointment buildAppointment(Long id, Shift shift, boolean isReminded) {
        return Appointment.builder()
                .id(id)
                .appointmentCode("LH261207" + String.format("%04d", id))
                .student(student)
                .shift(shift)
                .status("CONFIRMED")
                .isReminded(isReminded)
                .build();
    }

    @Test
    @DisplayName("Đóng ca đã kết thúc: quá endTime chuyển ENDED, chưa quá endTime giữ nguyên")
    void processExpiredShiftsAndNoShows_EndsOnlyPastShifts() {
        LocalDate today = LocalDate.of(2026, 12, 7);
        AppointmentScheduler scheduler = createSchedulerAt(LocalDateTime.of(today, LocalTime.of(9, 1)));

        Shift endedOpenShift = buildShift(1L, today, LocalTime.of(8, 30), LocalTime.of(9, 0), ShiftStatus.OPEN);
        Shift endedFullShift = buildShift(2L, today, LocalTime.of(8, 0), LocalTime.of(8, 30), ShiftStatus.FULL);
        Shift activeShift = buildShift(3L, today, LocalTime.of(9, 0), LocalTime.of(9, 30), ShiftStatus.FULL);

        when(shiftRepository.findActiveShiftsUpToDate(today))
                .thenReturn(List.of(endedOpenShift, endedFullShift, activeShift));
        when(appointmentRepository.findConfirmedUpToDateWithDetails(today)).thenReturn(List.of());

        scheduler.processExpiredShiftsAndNoShows();

        assertThat(endedOpenShift.getStatus()).isEqualTo(ShiftStatus.ENDED);
        assertThat(endedFullShift.getStatus()).isEqualTo(ShiftStatus.ENDED);
        assertThat(activeShift.getStatus()).isEqualTo(ShiftStatus.FULL);
        verify(shiftRepository).save(endedOpenShift);
        verify(shiftRepository).save(endedFullShift);
        verify(shiftRepository, never()).save(activeShift);
    }

    @Test
    @DisplayName("Quét NO_SHOW sát biên ân hạn 30 phút: +29p và +30p giữ CONFIRMED, +31p không phiếu chuyển NO_SHOW, +31p có phiếu giữ CONFIRMED")
    void processExpiredShiftsAndNoShows_Respects30MinuteGraceAndCheckup() {
        LocalDate today = LocalDate.of(2026, 12, 7);
        LocalDateTime fixedNow = LocalDateTime.of(today, LocalTime.of(9, 31));
        AppointmentScheduler scheduler = createSchedulerAt(fixedNow);

        // endTime 09:02 -> +29p (cutoff 09:32) -> giữ CONFIRMED
        Shift shift29m = buildShift(10L, today, LocalTime.of(8, 32), LocalTime.of(9, 2), ShiftStatus.ENDED);
        // endTime 09:01 -> đúng +30p (cutoff 09:31, now không after cutoff) -> giữ CONFIRMED
        Shift shift30m = buildShift(11L, today, LocalTime.of(8, 31), LocalTime.of(9, 1), ShiftStatus.ENDED);
        // endTime 09:00 -> +31p (cutoff 09:30)
        Shift shift31m = buildShift(12L, today, LocalTime.of(8, 30), LocalTime.of(9, 0), ShiftStatus.ENDED);

        Appointment apptWithinGrace29 = buildAppointment(101L, shift29m, true);
        Appointment apptExactBoundary30 = buildAppointment(102L, shift30m, true);
        Appointment apptNoCheckup31 = buildAppointment(103L, shift31m, true);
        Appointment apptHasCheckup31 = buildAppointment(104L, shift31m, true);

        when(shiftRepository.findActiveShiftsUpToDate(today)).thenReturn(List.of());
        when(appointmentRepository.findConfirmedUpToDateWithDetails(today))
                .thenReturn(List.of(apptWithinGrace29, apptExactBoundary30, apptNoCheckup31, apptHasCheckup31));
        when(medicalCheckupRepository.existsByAppointmentId(103L)).thenReturn(false);
        when(medicalCheckupRepository.existsByAppointmentId(104L)).thenReturn(true);

        int count = scheduler.processExpiredShiftsAndNoShows();

        assertThat(count).isEqualTo(1);
        assertThat(apptWithinGrace29.getStatus()).isEqualTo("CONFIRMED");
        assertThat(apptExactBoundary30.getStatus()).isEqualTo("CONFIRMED");
        assertThat(apptNoCheckup31.getStatus()).isEqualTo("NO_SHOW");
        assertThat(apptHasCheckup31.getStatus()).isEqualTo("CONFIRMED");
        verify(appointmentRepository).save(apptNoCheckup31);
        verify(appointmentRepository, never()).save(apptWithinGrace29);
        verify(appointmentRepository, never()).save(apptExactBoundary30);
        verify(appointmentRepository, never()).save(apptHasCheckup31);
    }

    @Test
    @DisplayName("Cửa sổ nhắc lịch 2 giờ: 119p & 120p thuộc danh sách, 121p & lịch đã qua giờ bị loại")
    void findDueAppointmentsForReminder_ChecksExact2HourWindow() {
        LocalDate today = LocalDate.of(2026, 12, 7);
        LocalDateTime fixedNow = LocalDateTime.of(today, LocalTime.of(8, 0));
        AppointmentScheduler scheduler = createSchedulerAt(fixedNow);

        Shift pastShift = buildShift(20L, today, LocalTime.of(8, 0), LocalTime.of(8, 30), ShiftStatus.FULL);
        Shift shift119m = buildShift(21L, today, LocalTime.of(9, 59), LocalTime.of(10, 29), ShiftStatus.FULL);
        Shift shift120m = buildShift(22L, today, LocalTime.of(10, 0), LocalTime.of(10, 30), ShiftStatus.FULL);
        Shift shift121m = buildShift(23L, today, LocalTime.of(10, 1), LocalTime.of(10, 31), ShiftStatus.FULL);

        Appointment pastAppt = buildAppointment(200L, pastShift, false);
        Appointment appt119m = buildAppointment(201L, shift119m, false);
        Appointment appt120m = buildAppointment(202L, shift120m, false);
        Appointment appt121m = buildAppointment(203L, shift121m, false);

        when(appointmentRepository.findUnremindedConfirmedForDates(List.of(today)))
                .thenReturn(List.of(pastAppt, appt119m, appt120m, appt121m));

        List<Appointment> due = scheduler.findDueAppointmentsForReminder();

        assertThat(due).extracting(Appointment::getId).containsExactly(201L, 202L);
        assertThat(scheduler.processUpcomingReminders()).isEqualTo(2);
        assertThat(appt119m.getIsReminded()).isTrue();
        assertThat(appt120m.getIsReminded()).isTrue();
        assertThat(pastAppt.getIsReminded()).isFalse();
        assertThat(appt121m.getIsReminded()).isFalse();

        verify(notificationDispatchService).notifyAppointmentReminder2Hours(appt119m);
        verify(notificationDispatchService).notifyAppointmentReminder2Hours(appt120m);
        verify(notificationDispatchService, never()).notifyAppointmentReminder2Hours(pastAppt);
        verify(notificationDispatchService, never()).notifyAppointmentReminder2Hours(appt121m);
        verify(appointmentRepository).save(appt119m);
        verify(appointmentRepository).save(appt120m);
        verify(appointmentRepository, never()).save(pastAppt);
        verify(appointmentRepository, never()).save(appt121m);
    }

    @Test
    @DisplayName("Cửa sổ nhắc lịch 2 giờ qua nửa đêm: truy vấn cả ngày hôm nay và ngày mai")
    void findDueAppointmentsForReminder_CrossesMidnightBoundary() {
        LocalDate today = LocalDate.of(2026, 12, 7);
        LocalDate tomorrow = LocalDate.of(2026, 12, 8);
        AppointmentScheduler scheduler = createSchedulerAt(LocalDateTime.of(today, LocalTime.of(23, 0)));

        Shift tomorrowEarlyShift = buildShift(30L, tomorrow, LocalTime.of(0, 30), LocalTime.of(1, 0), ShiftStatus.FULL);
        Appointment tomorrowAppt = buildAppointment(301L, tomorrowEarlyShift, false);

        when(appointmentRepository.findUnremindedConfirmedForDates(List.of(today, tomorrow)))
                .thenReturn(List.of(tomorrowAppt));

        List<Appointment> due = scheduler.findDueAppointmentsForReminder();

        assertThat(due).extracting(Appointment::getId).containsExactly(301L);
    }
}
