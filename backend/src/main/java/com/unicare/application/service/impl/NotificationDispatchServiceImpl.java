package com.unicare.application.service.impl;

import com.unicare.application.service.NotificationDispatchService;
import com.unicare.domain.entity.Appointment;
import com.unicare.domain.entity.Notification;
import com.unicare.domain.entity.NotificationRecipient;
import com.unicare.domain.entity.Shift;
import com.unicare.domain.entity.Student;
import com.unicare.domain.entity.User;
import com.unicare.domain.repository.NotificationRecipientRepository;
import com.unicare.domain.repository.NotificationRepository;
import com.unicare.infrastructure.notification.EmailNotificationSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Triển khai Engine gửi thông báo tự động cho 4 sự kiện lịch hẹn tư vấn tâm lý (UC-16).
 * Luôn lưu In-App trước (không kiểm tra cài đặt tắt), sau đó gọi hook gửi Email an toàn.
 */
@Service
public class NotificationDispatchServiceImpl implements NotificationDispatchService {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatchServiceImpl.class);

    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final String TYPE_APPOINTMENT_REMINDER = "APPOINTMENT_REMINDER";
    public static final String TOPIC_APPOINTMENT_BOOKED = "APPOINTMENT_BOOKED";
    public static final String TOPIC_APPOINTMENT_CANCELED = "APPOINTMENT_CANCELED";
    public static final String TOPIC_APPOINTMENT_RESCHEDULED = "APPOINTMENT_RESCHEDULED";
    public static final String TOPIC_APPOINTMENT_REMINDER_2H = "APPOINTMENT_REMINDER_2H";
    public static final String SCOPE_PERSONAL = "PERSONAL";
    public static final String STATUS_SENT = "SENT";
    public static final String ACTOR_STUDENT = "STUDENT";
    public static final String ACTOR_DOCTOR = "DOCTOR";
    public static final String ACTOR_MANAGER = "MANAGER";

    private static final int MAX_TITLE_LENGTH = 200;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final NotificationRepository notificationRepository;
    private final NotificationRecipientRepository notificationRecipientRepository;
    private final EmailNotificationSender emailNotificationSender;
    private final Clock clock;

    @Autowired
    public NotificationDispatchServiceImpl(
            NotificationRepository notificationRepository,
            NotificationRecipientRepository notificationRecipientRepository,
            ObjectProvider<EmailNotificationSender> emailNotificationSenderProvider
    ) {
        this(
                notificationRepository,
                notificationRecipientRepository,
                emailNotificationSenderProvider != null ? emailNotificationSenderProvider.getIfAvailable() : null,
                Clock.system(VIETNAM_ZONE)
        );
    }

    public NotificationDispatchServiceImpl(
            NotificationRepository notificationRepository,
            NotificationRecipientRepository notificationRecipientRepository
    ) {
        this(notificationRepository, notificationRecipientRepository, null, Clock.system(VIETNAM_ZONE));
    }

    public NotificationDispatchServiceImpl(
            NotificationRepository notificationRepository,
            NotificationRecipientRepository notificationRecipientRepository,
            EmailNotificationSender emailNotificationSender,
            Clock clock
    ) {
        this.notificationRepository = notificationRepository;
        this.notificationRecipientRepository = notificationRecipientRepository;
        this.emailNotificationSender = emailNotificationSender;
        this.clock = clock != null ? clock : Clock.system(VIETNAM_ZONE);
    }

    @Override
    @Transactional
    public void notifyAppointmentBooked(Appointment appointment) {
        if (appointment == null) {
            return;
        }

        String code = resolveAppointmentCode(appointment);
        Shift shift = appointment.getShift();
        String dateText = formatDate(shift != null ? shift.getShiftDate() : null);
        String slotText = formatTimeRange(shift);
        String roomText = formatRoom(shift);
        String counselorName = resolveCounselorName(shift);
        String studentLabel = resolveStudentLabel(appointment.getStudent());

        User studentUser = resolveStudentUser(appointment);
        User counselorUser = resolveCounselorUser(shift);

        String studentTitle = "Đặt lịch hẹn tư vấn tâm lý thành công (" + code + ")";
        String studentContent = String.format(
                "Lịch hẹn tư vấn tâm lý %s của bạn đã được xác nhận vào ngày %s, khung giờ %s với Chuyên gia tâm lý %s tại %s.",
                code, dateText, slotText, counselorName, roomText
        );
        dispatchPersonalNotification(studentUser, TOPIC_APPOINTMENT_BOOKED, studentTitle, studentContent);

        String counselorTitle = "Có lịch hẹn tư vấn tâm lý mới (" + code + ")";
        String counselorContent = String.format(
                "Sinh viên %s đã đặt lịch hẹn tư vấn tâm lý %s vào ngày %s, khung giờ %s tại %s.",
                studentLabel, code, dateText, slotText, roomText
        );
        dispatchPersonalNotification(counselorUser, TOPIC_APPOINTMENT_BOOKED, counselorTitle, counselorContent);
    }

    @Override
    @Transactional
    public void notifyAppointmentCanceled(Appointment appointment, String actor, String reason) {
        if (appointment == null) {
            return;
        }

        String normalizedActor = normalizeActor(actor);
        String effectiveReason = normalizeReason(reason);
        String code = resolveAppointmentCode(appointment);
        Shift shift = appointment.getShift();
        String dateText = formatDate(shift != null ? shift.getShiftDate() : null);
        String slotText = formatTimeRange(shift);
        String roomText = formatRoom(shift);
        String counselorName = resolveCounselorName(shift);
        String studentLabel = resolveStudentLabel(appointment.getStudent());

        User studentUser = resolveStudentUser(appointment);
        User counselorUser = resolveCounselorUser(shift);

        if (ACTOR_STUDENT.equals(normalizedActor)) {
            String studentTitle = "Xác nhận hủy lịch hẹn tư vấn (" + code + ")";
            String studentContent = String.format(
                    "Bạn đã hủy lịch hẹn tư vấn tâm lý %s vào ngày %s (%s) với Chuyên gia tâm lý %s tại %s. Lý do: %s.",
                    code, dateText, slotText, counselorName, roomText, effectiveReason
            );
            dispatchPersonalNotification(studentUser, TOPIC_APPOINTMENT_CANCELED, studentTitle, studentContent);

            String counselorTitle = "Sinh viên đã hủy lịch hẹn tư vấn (" + code + ")";
            String counselorContent = String.format(
                    "Sinh viên %s đã hủy lịch hẹn tư vấn tâm lý %s vào ngày %s (%s) tại %s. Lý do: %s.",
                    studentLabel, code, dateText, slotText, roomText, effectiveReason
            );
            dispatchPersonalNotification(counselorUser, TOPIC_APPOINTMENT_CANCELED, counselorTitle, counselorContent);
            return;
        }

        if (ACTOR_DOCTOR.equals(normalizedActor)) {
            String studentTitle = "Chuyên gia tâm lý đã hủy lịch hẹn tư vấn (" + code + ")";
            String studentContent = String.format(
                    "Chuyên gia tâm lý %s đã hủy lịch hẹn tư vấn %s vào ngày %s (%s) tại %s. Lý do: %s. Vui lòng đặt lại khung giờ khác nếu cần hỗ trợ.",
                    counselorName, code, dateText, slotText, roomText, effectiveReason
            );
            dispatchPersonalNotification(studentUser, TOPIC_APPOINTMENT_CANCELED, studentTitle, studentContent);
            return;
        }

        if (ACTOR_MANAGER.equals(normalizedActor)) {
            String studentTitle = "Phòng CTSV đã hủy lịch hẹn tư vấn (" + code + ")";
            String studentContent = String.format(
                    "Phòng CTSV đã hủy lịch hẹn tư vấn tâm lý %s vào ngày %s (%s) với Chuyên gia tâm lý %s tại %s. Lý do: %s.",
                    code, dateText, slotText, counselorName, roomText, effectiveReason
            );
            dispatchPersonalNotification(studentUser, TOPIC_APPOINTMENT_CANCELED, studentTitle, studentContent);

            String counselorTitle = "Phòng CTSV đã hủy lịch hẹn tư vấn (" + code + ")";
            String counselorContent = String.format(
                    "Phòng CTSV đã hủy lịch hẹn tư vấn tâm lý %s của sinh viên %s vào ngày %s (%s) tại %s. Lý do: %s.",
                    code, studentLabel, dateText, slotText, roomText, effectiveReason
            );
            dispatchPersonalNotification(counselorUser, TOPIC_APPOINTMENT_CANCELED, counselorTitle, counselorContent);
            return;
        }

        log.warn("Actor hủy lịch không xác định '{}', gửi thông báo an toàn cho sinh viên cho lịch {}", actor, code);
        String fallbackTitle = "Lịch hẹn tư vấn đã bị hủy (" + code + ")";
        String fallbackContent = String.format(
                "Lịch hẹn tư vấn tâm lý %s vào ngày %s (%s) đã bị hủy. Lý do: %s.",
                code, dateText, slotText, effectiveReason
        );
        dispatchPersonalNotification(studentUser, TOPIC_APPOINTMENT_CANCELED, fallbackTitle, fallbackContent);
    }

    @Override
    @Transactional
    public void notifyAppointmentRescheduled(Appointment appointment, Shift oldShift, String actor, String reason) {
        if (appointment == null) {
            return;
        }

        String normalizedActor = normalizeActor(actor);
        String effectiveReason = normalizeReason(reason);
        String code = resolveAppointmentCode(appointment);

        String oldDateText = formatDate(oldShift != null ? oldShift.getShiftDate() : null);
        String oldSlotText = formatTimeRange(oldShift);

        Shift newShift = appointment.getShift();
        String newDateText = formatDate(newShift != null ? newShift.getShiftDate() : null);
        String newSlotText = formatTimeRange(newShift);
        String newRoomText = formatRoom(newShift);
        String newCounselorName = resolveCounselorName(newShift);
        String studentLabel = resolveStudentLabel(appointment.getStudent());

        User studentUser = resolveStudentUser(appointment);
        User newCounselorUser = resolveCounselorUser(newShift);
        User oldCounselorUser = resolveCounselorUser(oldShift);

        String scheduleTransition = String.format(
                "%s (%s) sang %s (%s) tại %s",
                oldDateText, oldSlotText, newDateText, newSlotText, newRoomText
        );

        if (ACTOR_STUDENT.equals(normalizedActor)) {
            String studentTitle = "Xác nhận dời lịch hẹn tư vấn (" + code + ")";
            String studentContent = String.format(
                    "Bạn đã dời lịch hẹn tư vấn tâm lý %s từ %s với Chuyên gia tâm lý %s. Lý do: %s.",
                    code, scheduleTransition, newCounselorName, effectiveReason
            );
            dispatchPersonalNotification(studentUser, TOPIC_APPOINTMENT_RESCHEDULED, studentTitle, studentContent);

            notifyCounselorsOnReschedule(
                    newCounselorUser,
                    oldCounselorUser,
                    "Sinh viên đã dời lịch hẹn tư vấn (" + code + ")",
                    String.format(
                            "Sinh viên %s đã dời lịch hẹn tư vấn %s từ %s. Lý do: %s.",
                            studentLabel, code, scheduleTransition, effectiveReason
                    ),
                    code,
                    studentLabel,
                    oldDateText,
                    oldSlotText,
                    newDateText,
                    newSlotText,
                    "Sinh viên",
                    effectiveReason
            );
            return;
        }

        if (ACTOR_DOCTOR.equals(normalizedActor)) {
            String studentTitle = "Chuyên gia tâm lý đã dời lịch hẹn tư vấn (" + code + ")";
            String studentContent = String.format(
                    "Chuyên gia tâm lý %s đã dời lịch hẹn tư vấn %s của bạn từ %s. Lý do: %s.",
                    newCounselorName, code, scheduleTransition, effectiveReason
            );
            dispatchPersonalNotification(studentUser, TOPIC_APPOINTMENT_RESCHEDULED, studentTitle, studentContent);
            return;
        }

        if (ACTOR_MANAGER.equals(normalizedActor)) {
            String studentTitle = "Phòng CTSV đã dời lịch hẹn tư vấn (" + code + ")";
            String studentContent = String.format(
                    "Phòng CTSV đã dời lịch hẹn tư vấn tâm lý %s của bạn từ %s với Chuyên gia tâm lý %s. Lý do: %s.",
                    code, scheduleTransition, newCounselorName, effectiveReason
            );
            dispatchPersonalNotification(studentUser, TOPIC_APPOINTMENT_RESCHEDULED, studentTitle, studentContent);

            notifyCounselorsOnReschedule(
                    newCounselorUser,
                    oldCounselorUser,
                    "Phòng CTSV đã dời lịch hẹn tư vấn (" + code + ")",
                    String.format(
                            "Phòng CTSV đã dời lịch hẹn tư vấn %s của sinh viên %s từ %s. Lý do: %s.",
                            code, studentLabel, scheduleTransition, effectiveReason
                    ),
                    code,
                    studentLabel,
                    oldDateText,
                    oldSlotText,
                    newDateText,
                    newSlotText,
                    "Phòng CTSV",
                    effectiveReason
            );
            return;
        }

        log.warn("Actor dời lịch không xác định '{}', gửi thông báo an toàn cho sinh viên cho lịch {}", actor, code);
        String fallbackTitle = "Lịch hẹn tư vấn đã được dời (" + code + ")";
        String fallbackContent = String.format(
                "Lịch hẹn tư vấn tâm lý %s đã được dời từ %s với Chuyên gia tâm lý %s. Lý do: %s.",
                code, scheduleTransition, newCounselorName, effectiveReason
        );
        dispatchPersonalNotification(studentUser, TOPIC_APPOINTMENT_RESCHEDULED, fallbackTitle, fallbackContent);
    }

    @Override
    @Transactional
    public void notifyAppointmentReminder2Hours(Appointment appointment) {
        if (appointment == null) {
            return;
        }

        String code = resolveAppointmentCode(appointment);
        Shift shift = appointment.getShift();
        String dateText = formatDate(shift != null ? shift.getShiftDate() : null);
        String slotText = formatTimeRange(shift);
        String roomText = formatRoom(shift);
        String counselorName = resolveCounselorName(shift);
        User studentUser = resolveStudentUser(appointment);

        String title = "Nhắc lịch hẹn tư vấn tâm lý sau 2 giờ (" + code + ")";
        String content = String.format(
                "Bạn có lịch hẹn tư vấn tâm lý %s sắp diễn ra vào ngày %s, khung giờ %s với Chuyên gia tâm lý %s tại %s. Vui lòng có mặt đúng giờ.",
                code, dateText, slotText, counselorName, roomText
        );
        dispatchPersonalNotification(studentUser, TOPIC_APPOINTMENT_REMINDER_2H, title, content);
    }

    private void notifyCounselorsOnReschedule(
            User newCounselorUser,
            User oldCounselorUser,
            String newCounselorTitle,
            String newCounselorContent,
            String code,
            String studentLabel,
            String oldDateText,
            String oldSlotText,
            String newDateText,
            String newSlotText,
            String actorLabel,
            String effectiveReason
    ) {
        dispatchPersonalNotification(newCounselorUser, TOPIC_APPOINTMENT_RESCHEDULED, newCounselorTitle, newCounselorContent);

        if (oldCounselorUser != null
                && oldCounselorUser.getId() != null
                && (newCounselorUser == null || !Objects.equals(oldCounselorUser.getId(), newCounselorUser.getId()))) {
            String oldCounselorTitle = actorLabel + " đã chuyển lịch hẹn tư vấn sang chuyên gia khác (" + code + ")";
            String oldCounselorContent = String.format(
                    "%s đã dời lịch hẹn tư vấn %s của sinh viên %s khỏi khung giờ %s (%s) sang khung giờ mới %s (%s). Lý do: %s.",
                    actorLabel, code, studentLabel, oldDateText, oldSlotText, newDateText, newSlotText, effectiveReason
            );
            dispatchPersonalNotification(oldCounselorUser, TOPIC_APPOINTMENT_RESCHEDULED, oldCounselorTitle, oldCounselorContent);
        }
    }

    private void dispatchPersonalNotification(User recipientUser, String topic, String title, String content) {
        if (recipientUser == null || recipientUser.getId() == null) {
            log.warn("Bỏ qua gửi thông báo {} vì không xác định được người nhận hợp lệ", topic);
            return;
        }

        Notification notification = Notification.builder()
                .type(TYPE_APPOINTMENT_REMINDER)
                .topic(topic)
                .title(truncateTitle(title))
                .content(content)
                .targetScope(SCOPE_PERSONAL)
                .scopeValue(null)
                .status(STATUS_SENT)
                .author(null)
                .createdAt(OffsetDateTime.now(clock))
                .build();

        Notification savedNotification = notificationRepository.save(notification);
        if (savedNotification == null) {
            savedNotification = notification;
        }

        NotificationRecipient recipient = NotificationRecipient.builder()
                .notification(savedNotification)
                .user(recipientUser)
                .isRead(false)
                .isPushed(false)
                .build();

        NotificationRecipient savedRecipient = notificationRecipientRepository.save(recipient);
        if (savedRecipient == null) {
            savedRecipient = recipient;
        }

        if (emailNotificationSender != null) {
            try {
                emailNotificationSender.sendNotificationEmailsAsync(savedNotification, List.of(savedRecipient));
            } catch (Exception ex) {
                log.warn("Lỗi gửi email thông báo {} cho user {}: {}", topic, recipientUser.getId(), ex.getMessage());
            }
        }
    }

    private String normalizeActor(String actor) {
        if (actor == null || actor.isBlank()) {
            return "";
        }
        String upper = actor.trim().toUpperCase(Locale.ROOT);
        if (ACTOR_STUDENT.equals(upper) || "SINH_VIEN".equals(upper)) {
            return ACTOR_STUDENT;
        }
        if (ACTOR_DOCTOR.equals(upper) || "NHAN_VIEN_Y_TE".equals(upper)) {
            return ACTOR_DOCTOR;
        }
        if (ACTOR_MANAGER.equals(upper) || "BAN_QUAN_LY".equals(upper)) {
            return ACTOR_MANAGER;
        }
        return upper;
    }

    private String normalizeReason(String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            return "Không nêu lý do";
        }
        return reason.trim();
    }

    private String resolveAppointmentCode(Appointment appointment) {
        if (appointment.getAppointmentCode() != null && !appointment.getAppointmentCode().isBlank()) {
            return appointment.getAppointmentCode().trim();
        }
        return appointment.getId() != null ? "#" + appointment.getId() : "N/A";
    }

    private User resolveStudentUser(Appointment appointment) {
        Student student = appointment.getStudent();
        return student != null ? student.getUser() : null;
    }

    private User resolveCounselorUser(Shift shift) {
        return shift != null ? shift.getDoctor() : null;
    }

    private String resolveCounselorName(Shift shift) {
        User counselor = resolveCounselorUser(shift);
        if (counselor != null && counselor.getFullName() != null && !counselor.getFullName().isBlank()) {
            return counselor.getFullName().trim();
        }
        return "phụ trách";
    }

    private String resolveStudentLabel(Student student) {
        if (student == null) {
            return "Sinh viên";
        }
        String fullName = (student.getUser() != null && student.getUser().getFullName() != null)
                ? student.getUser().getFullName().trim()
                : "";
        String studentCode = student.getStudentCode() != null ? student.getStudentCode().trim() : "";
        if (!fullName.isEmpty() && !studentCode.isEmpty()) {
            return fullName + " (" + studentCode + ")";
        }
        if (!fullName.isEmpty()) {
            return fullName;
        }
        if (!studentCode.isEmpty()) {
            return studentCode;
        }
        return "Sinh viên";
    }

    private String formatDate(LocalDate date) {
        return date != null ? date.format(DATE_FORMAT) : "N/A";
    }

    private String formatTimeRange(Shift shift) {
        if (shift == null) {
            return "N/A";
        }
        LocalTime start = shift.getStartTime();
        LocalTime end = shift.getEndTime();
        if (start != null && end != null) {
            return start.format(TIME_FORMAT) + " - " + end.format(TIME_FORMAT);
        }
        if (start != null) {
            return start.format(TIME_FORMAT);
        }
        return "N/A";
    }

    private String formatRoom(Shift shift) {
        if (shift != null && shift.getRoom() != null && !shift.getRoom().isBlank()) {
            return shift.getRoom().trim();
        }
        return "Phòng tư vấn tâm lý";
    }

    private String truncateTitle(String title) {
        if (title == null) {
            return "Thông báo lịch hẹn tư vấn";
        }
        String trimmed = title.trim();
        if (trimmed.length() <= MAX_TITLE_LENGTH) {
            return trimmed;
        }
        return trimmed.substring(0, MAX_TITLE_LENGTH);
    }
}
