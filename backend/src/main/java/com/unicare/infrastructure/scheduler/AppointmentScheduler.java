package com.unicare.infrastructure.scheduler;

import com.unicare.domain.entity.Appointment;
import com.unicare.domain.entity.Shift;
import com.unicare.domain.enums.ShiftStatus;
import com.unicare.domain.repository.AppointmentRepository;
import com.unicare.domain.repository.MedicalCheckupRepository;
import com.unicare.domain.repository.ShiftRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Tiến trình nền định kỳ xử lý nhắc lịch hẹn trước 2 giờ, đóng ca tư vấn đã kết thúc
 * và tự động chuyển trạng thái NO_SHOW sau thời gian ân hạn 30 phút.
 */
@Component
@Slf4j
public class AppointmentScheduler {

    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final long REMINDER_WINDOW_MINUTES = 120L;
    public static final long NO_SHOW_GRACE_MINUTES = 30L;
    private static final String STATUS_NO_SHOW = "NO_SHOW";

    private final AppointmentRepository appointmentRepository;
    private final ShiftRepository shiftRepository;
    private final MedicalCheckupRepository medicalCheckupRepository;
    private final Clock clock;

    @Autowired
    public AppointmentScheduler(
            AppointmentRepository appointmentRepository,
            ShiftRepository shiftRepository,
            MedicalCheckupRepository medicalCheckupRepository
    ) {
        this(
                appointmentRepository,
                shiftRepository,
                medicalCheckupRepository,
                Clock.system(VIETNAM_ZONE)
        );
    }

    public AppointmentScheduler(
            AppointmentRepository appointmentRepository,
            ShiftRepository shiftRepository,
            MedicalCheckupRepository medicalCheckupRepository,
            Clock clock
    ) {
        this.appointmentRepository = appointmentRepository;
        this.shiftRepository = shiftRepository;
        this.medicalCheckupRepository = medicalCheckupRepository;
        this.clock = clock;
    }

    /**
     * Chạy định kỳ mỗi 5 phút để kiểm tra nhắc lịch 2 giờ, đóng ca đã qua và quét NO_SHOW.
     */
    @Scheduled(fixedDelay = 300000)
    public void runScheduledJobs() {
        processUpcomingReminders();
        processExpiredShiftsAndNoShows();
    }

    /**
     * Đóng các ca tư vấn đã qua giờ kết thúc và chuyển các lịch CONFIRMED chưa có phiếu tư vấn
     * sang NO_SHOW sau khi quá giờ kết thúc ca 30 phút.
     *
     * @return số lượng lịch hẹn đã chuyển sang NO_SHOW
     */
    @Transactional
    public int processExpiredShiftsAndNoShows() {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();

        List<Shift> activeShifts = shiftRepository.findActiveShiftsUpToDate(today);
        for (Shift shift : activeShifts) {
            LocalDateTime shiftEnd = LocalDateTime.of(shift.getShiftDate(), shift.getEndTime());
            if (shiftEnd.isBefore(now)) {
                shift.setStatus(ShiftStatus.ENDED);
                shiftRepository.save(shift);
            }
        }

        List<Appointment> confirmedAppointments = appointmentRepository.findConfirmedUpToDateWithDetails(today);
        int noShowCount = 0;
        for (Appointment appointment : confirmedAppointments) {
            Shift shift = appointment.getShift();
            LocalDateTime cutoff = LocalDateTime.of(shift.getShiftDate(), shift.getEndTime())
                    .plusMinutes(NO_SHOW_GRACE_MINUTES);
            if (now.isAfter(cutoff) && !medicalCheckupRepository.existsByAppointmentId(appointment.getId())) {
                appointment.setStatus(STATUS_NO_SHOW);
                appointmentRepository.save(appointment);
                noShowCount++;
            }
        }

        if (noShowCount > 0) {
            log.info("Đã tự động chuyển {} lịch hẹn quá hạn ân hạn {} phút sang trạng thái NO_SHOW.",
                    noShowCount, NO_SHOW_GRACE_MINUTES);
        }
        return noShowCount;
    }

    /**
     * Tìm danh sách lịch hẹn CONFIRMED chưa được nhắc nằm trong cửa sổ (now, now + 120 phút].
     */
    @Transactional(readOnly = true)
    public List<Appointment> findDueAppointmentsForReminder() {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime windowEnd = now.plusMinutes(REMINDER_WINDOW_MINUTES);

        List<LocalDate> dates = new ArrayList<>(2);
        LocalDate today = now.toLocalDate();
        dates.add(today);
        if (!windowEnd.toLocalDate().equals(today)) {
            dates.add(windowEnd.toLocalDate());
        }

        List<Appointment> candidates = appointmentRepository.findUnremindedConfirmedForDates(dates);
        List<Appointment> dueAppointments = new ArrayList<>();
        for (Appointment appointment : candidates) {
            Shift shift = appointment.getShift();
            LocalDateTime startDateTime = LocalDateTime.of(shift.getShiftDate(), shift.getStartTime());
            if (startDateTime.isAfter(now) && !startDateTime.isAfter(windowEnd)) {
                dueAppointments.add(appointment);
            }
        }
        return dueAppointments;
    }

    /**
     * Xử lý nhắc lịch hẹn trước 2 giờ.
     * Lưu ý Phase 1: Chưa cập nhật isReminded = true do chờ BE1 hoàn thiện NotificationDispatchService.
     */
    @Transactional
    public int processUpcomingReminders() {
        List<Appointment> dueAppointments = findDueAppointmentsForReminder();
        if (!dueAppointments.isEmpty()) {
            // TODO (Sprint 8 - Phase 2 sau khi BE1 merge NotificationDispatchService):
            // Duyệt từng appointment -> notificationDispatchService.notifyAppointmentReminder2Hours(appointment)
            // -> appointment.setIsReminded(true); appointmentRepository.save(appointment);
            log.debug("Phát hiện {} lịch hẹn đến hạn nhắc trước 2 giờ (đang chờ nối NotificationDispatchService).",
                    dueAppointments.size());
        }
        return dueAppointments.size();
    }
}
