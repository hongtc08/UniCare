package com.unicare.application.service.impl;

import com.unicare.application.service.NotificationDispatchService;
import com.unicare.domain.entity.Appointment;
import com.unicare.domain.entity.Handbook;
import com.unicare.domain.entity.MedicalCheckup;
import com.unicare.domain.entity.MedicalStaff;
import com.unicare.domain.entity.Notification;
import com.unicare.domain.entity.NotificationRecipient;
import com.unicare.domain.entity.Shift;
import com.unicare.domain.entity.Student;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.UserStatus;
import com.unicare.domain.repository.NotificationRecipientRepository;
import com.unicare.domain.repository.NotificationRepository;
import com.unicare.domain.repository.UserRepository;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    public static final String TYPE_COUNSELING_RESULT = "COUNSELING_RESULT";
    public static final String TYPE_HANDBOOK_REVIEW = "HANDBOOK_REVIEW";
    public static final String TOPIC_APPOINTMENT_BOOKED = "APPOINTMENT_BOOKED";
    public static final String TOPIC_APPOINTMENT_CANCELED = "APPOINTMENT_CANCELED";
    public static final String TOPIC_APPOINTMENT_RESCHEDULED = "APPOINTMENT_RESCHEDULED";
    public static final String TOPIC_APPOINTMENT_REMINDER_2H = "APPOINTMENT_REMINDER_2H";
    public static final String TOPIC_COUNSELING_COMPLETED = "COUNSELING_COMPLETED";
    public static final String TOPIC_COUNSELING_RESULT_CTSV = "COUNSELING_RESULT_CTSV";
    public static final String TOPIC_HANDBOOK_SUBMITTED = "HANDBOOK_SUBMITTED";
    public static final String TOPIC_HANDBOOK_APPROVED = "HANDBOOK_APPROVED";
    public static final String TOPIC_HANDBOOK_REJECTED = "HANDBOOK_REJECTED";
    public static final String TOPIC_HANDBOOK_REVIEWED = "HANDBOOK_REVIEWED";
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
    private final UserRepository userRepository;
    private final EmailNotificationSender emailNotificationSender;
    private final Clock clock;

    @Autowired
    public NotificationDispatchServiceImpl(
            NotificationRepository notificationRepository,
            NotificationRecipientRepository notificationRecipientRepository,
            ObjectProvider<UserRepository> userRepositoryProvider,
            ObjectProvider<EmailNotificationSender> emailNotificationSenderProvider
    ) {
        this(
                notificationRepository,
                notificationRecipientRepository,
                userRepositoryProvider != null ? userRepositoryProvider.getIfAvailable() : null,
                emailNotificationSenderProvider != null ? emailNotificationSenderProvider.getIfAvailable() : null,
                Clock.system(VIETNAM_ZONE)
        );
    }

    public NotificationDispatchServiceImpl(
            NotificationRepository notificationRepository,
            NotificationRecipientRepository notificationRecipientRepository
    ) {
        this(notificationRepository, notificationRecipientRepository, null, null, Clock.system(VIETNAM_ZONE));
    }

    public NotificationDispatchServiceImpl(
            NotificationRepository notificationRepository,
            NotificationRecipientRepository notificationRecipientRepository,
            EmailNotificationSender emailNotificationSender,
            Clock clock
    ) {
        this(notificationRepository, notificationRecipientRepository, null, emailNotificationSender, clock);
    }

    public NotificationDispatchServiceImpl(
            NotificationRepository notificationRepository,
            NotificationRecipientRepository notificationRecipientRepository,
            UserRepository userRepository,
            EmailNotificationSender emailNotificationSender,
            Clock clock
    ) {
        this.notificationRepository = notificationRepository;
        this.notificationRecipientRepository = notificationRecipientRepository;
        this.userRepository = userRepository;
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

        User studentUser = resolveStudentUser(appointment);

        String studentTitle = "Đặt lịch hẹn tư vấn tâm lý thành công (" + code + ")";
        String studentContent = String.format(
                "Lịch hẹn tư vấn tâm lý %s của bạn đã được xác nhận vào ngày %s, khung giờ %s với Chuyên gia tâm lý %s tại %s.",
                code, dateText, slotText, counselorName, roomText
        );
        dispatchPersonalNotification(studentUser, TOPIC_APPOINTMENT_BOOKED, studentTitle, studentContent);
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
        User studentUser = resolveStudentUser(appointment);

        if (ACTOR_STUDENT.equals(normalizedActor)) {
            String studentTitle = "Xác nhận hủy lịch hẹn tư vấn (" + code + ")";
            String studentContent = String.format(
                    "Bạn đã hủy lịch hẹn tư vấn tâm lý %s vào ngày %s (%s) với Chuyên gia tâm lý %s tại %s. Lý do: %s.",
                    code, dateText, slotText, counselorName, roomText, effectiveReason
            );
            dispatchPersonalNotification(studentUser, TOPIC_APPOINTMENT_CANCELED, studentTitle, studentContent);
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

        User studentUser = resolveStudentUser(appointment);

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

    @Override
    @Transactional
    public void notifyCounselingCompleted(MedicalCheckup checkup) {
        if (checkup == null) {
            return;
        }

        String displayCode = resolveCounselingDisplayCode(checkup);
        String counselorName = resolveCounselorNameFromCheckup(checkup);
        User studentUser = checkup.getStudent() != null ? checkup.getStudent().getUser() : null;

        String studentTitle = "Đã có kết quả & đề xuất buổi tư vấn (" + displayCode + ")";
        String studentContent = String.format(
                "Chuyên gia tâm lý %s đã hoàn tất buổi tư vấn %s. Bạn có thể vào mục Lịch hẹn hoặc Hồ sơ sức khỏe để xem nhận xét và đề xuất dành cho bạn.",
                counselorName, displayCode
        );
        dispatchPersonalNotification(
                studentUser,
                TYPE_COUNSELING_RESULT,
                TOPIC_COUNSELING_COMPLETED,
                studentTitle,
                studentContent
        );

        if (userRepository == null) {
            return;
        }

        List<User> ctsvUsers = userRepository.findByRoleAndStatus(Role.BAN_QUAN_LY, UserStatus.ACTIVE);
        if (ctsvUsers == null || ctsvUsers.isEmpty()) {
            return;
        }

        String studentLabel = resolveStudentLabel(checkup.getStudent());
        String priorityLabel = formatPriorityLevel(checkup.getPriorityLevel());
        String supportSuggestion = (checkup.getSchoolSupportSuggestion() != null
                && !checkup.getSchoolSupportSuggestion().isBlank())
                ? checkup.getSchoolSupportSuggestion().trim()
                : "Không có đề xuất hỗ trợ thêm";

        // Chỉ gửi tóm tắt điều phối + đề xuất hỗ trợ cho CTSV, tuyệt đối không gửi triệu chứng/chẩn đoán nhạy cảm
        String ctsvTitle = "Kết quả buổi tư vấn tâm lý mới (" + displayCode + ")";
        String ctsvContent = String.format(
                "Buổi tư vấn %s của sinh viên %s với Chuyên gia tâm lý %s đã hoàn tất. Mức độ ưu tiên: %s. Đề xuất hỗ trợ CTSV: %s. Vui lòng kiểm tra và xác nhận tiếp nhận.",
                displayCode, studentLabel, counselorName, priorityLabel, supportSuggestion
        );
        dispatchPersonalNotifications(
                ctsvUsers,
                TYPE_COUNSELING_RESULT,
                TOPIC_COUNSELING_RESULT_CTSV,
                ctsvTitle,
                ctsvContent
        );
    }

    @Override
    @Transactional
    public void notifyHandbookSubmitted(Handbook handbook, User authorUser, boolean isResubmission) {
        if (handbook == null || userRepository == null) {
            return;
        }

        List<User> ctsvUsers = userRepository.findByRoleAndStatus(Role.BAN_QUAN_LY, UserStatus.ACTIVE);
        if (ctsvUsers == null || ctsvUsers.isEmpty()) {
            return;
        }

        String handbookTitle = (handbook.getTitle() != null && !handbook.getTitle().isBlank())
                ? handbook.getTitle().trim()
                : ("#" + handbook.getId());
        String authorName = (authorUser != null && authorUser.getFullName() != null
                && !authorUser.getFullName().isBlank())
                ? authorUser.getFullName().trim()
                : "Chuyên gia tâm lý";

        String title = isResubmission
                ? "Bài viết cẩm nang được gửi duyệt lại"
                : "Có bài viết cẩm nang mới chờ duyệt";
        String content = isResubmission
                ? String.format(
                        "Chuyên gia tâm lý %s đã chỉnh sửa và gửi duyệt lại bài viết cẩm nang \"%s\". Vui lòng kiểm tra và xét duyệt.",
                        authorName, handbookTitle)
                : String.format(
                        "Chuyên gia tâm lý %s đã gửi bài viết cẩm nang mới \"%s\" chờ Phòng CTSV phê duyệt.",
                        authorName, handbookTitle);

        dispatchPersonalNotifications(
                ctsvUsers,
                TYPE_HANDBOOK_REVIEW,
                TOPIC_HANDBOOK_SUBMITTED,
                title,
                content
        );
    }

    @Override
    @Transactional
    public void notifyHandbookReviewed(Handbook handbook, User authorUser, boolean approved, String rejectReason) {
        if (handbook == null || authorUser == null || authorUser.getId() == null) {
            return;
        }

        String handbookTitle = (handbook.getTitle() != null && !handbook.getTitle().isBlank())
                ? handbook.getTitle().trim()
                : ("#" + handbook.getId());

        if (approved) {
            String title = "Bài viết cẩm nang đã được duyệt đăng";
            String content = String.format(
                    "Bài viết cẩm nang \"%s\" của bạn đã được Phòng CTSV phê duyệt và xuất bản trên hệ thống.",
                    handbookTitle
            );
            dispatchPersonalNotification(
                    authorUser,
                    TYPE_HANDBOOK_REVIEW,
                    TOPIC_HANDBOOK_APPROVED,
                    title,
                    content
            );
            return;
        }

        String effectiveReason = normalizeReason(rejectReason);
        String title = "Bài viết cẩm nang cần chỉnh sửa";
        String content = String.format(
                "Bài viết cẩm nang \"%s\" của bạn chưa được phê duyệt. Lý do: %s. Vui lòng chỉnh sửa và gửi duyệt lại.",
                handbookTitle, effectiveReason
        );
        dispatchPersonalNotification(
                authorUser,
                TYPE_HANDBOOK_REVIEW,
                TOPIC_HANDBOOK_REJECTED,
                title,
                content
        );
    }

    private void dispatchPersonalNotification(User recipientUser, String topic, String title, String content) {
        dispatchPersonalNotification(recipientUser, TYPE_APPOINTMENT_REMINDER, topic, title, content);
    }

    private void dispatchPersonalNotification(
            User recipientUser,
            String type,
            String topic,
            String title,
            String content
    ) {
        if (recipientUser == null || recipientUser.getId() == null) {
            log.warn("Bỏ qua gửi thông báo {} vì không xác định được người nhận hợp lệ", topic);
            return;
        }
        dispatchPersonalNotifications(List.of(recipientUser), type, topic, title, content);
    }

    private void dispatchPersonalNotifications(
            List<User> recipientUsers,
            String type,
            String topic,
            String title,
            String content
    ) {
        if (recipientUsers == null || recipientUsers.isEmpty()) {
            return;
        }

        Map<Long, User> uniqueUsers = new LinkedHashMap<>();
        for (User user : recipientUsers) {
            if (user != null && user.getId() != null) {
                uniqueUsers.putIfAbsent(user.getId(), user);
            }
        }
        if (uniqueUsers.isEmpty()) {
            log.warn("Bỏ qua gửi thông báo {} vì không xác định được người nhận hợp lệ", topic);
            return;
        }

        Notification notification = Notification.builder()
                .type(type)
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

        List<NotificationRecipient> recipientsToSave = new ArrayList<>(uniqueUsers.size());
        for (User user : uniqueUsers.values()) {
            recipientsToSave.add(NotificationRecipient.builder()
                    .notification(savedNotification)
                    .user(user)
                    .isRead(false)
                    .isPushed(false)
                    .build());
        }

        List<NotificationRecipient> savedRecipients;
        if (recipientsToSave.size() == 1) {
            NotificationRecipient savedOne = notificationRecipientRepository.save(recipientsToSave.get(0));
            savedRecipients = List.of(savedOne != null ? savedOne : recipientsToSave.get(0));
        } else {
            List<NotificationRecipient> batchSaved = notificationRecipientRepository.saveAll(recipientsToSave);
            savedRecipients = (batchSaved != null && !batchSaved.isEmpty()) ? batchSaved : recipientsToSave;
        }

        if (emailNotificationSender != null) {
            try {
                emailNotificationSender.sendNotificationEmailsAsync(savedNotification, savedRecipients);
            } catch (Exception ex) {
                log.warn("Lỗi gửi email thông báo {} tới {} người nhận: {}",
                        topic, savedRecipients.size(), ex.getMessage());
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

    private String resolveCounselorNameFromCheckup(MedicalCheckup checkup) {
        MedicalStaff staff = checkup.getStaff();
        if (staff != null && staff.getUser() != null
                && staff.getUser().getFullName() != null && !staff.getUser().getFullName().isBlank()) {
            return staff.getUser().getFullName().trim();
        }
        Appointment appointment = checkup.getAppointment();
        return resolveCounselorName(appointment != null ? appointment.getShift() : null);
    }

    private String resolveCounselingDisplayCode(MedicalCheckup checkup) {
        Appointment appointment = checkup.getAppointment();
        if (appointment != null && appointment.getAppointmentCode() != null && !appointment.getAppointmentCode().isBlank()) {
            return appointment.getAppointmentCode().trim();
        }
        if (checkup.getCheckupCode() != null && !checkup.getCheckupCode().isBlank()) {
            return checkup.getCheckupCode().trim();
        }
        return checkup.getId() != null ? "#" + checkup.getId() : "N/A";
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

    private String formatPriorityLevel(String priorityLevel) {
        if (priorityLevel == null || priorityLevel.isBlank()) {
            return "Chưa phân loại";
        }
        return switch (priorityLevel.trim().toUpperCase(Locale.ROOT)) {
            case "LOW" -> "Thấp (LOW)";
            case "MEDIUM" -> "Trung bình (MEDIUM)";
            case "HIGH" -> "Cao (HIGH)";
            case "CRITICAL" -> "Khẩn cấp (CRITICAL)";
            default -> priorityLevel.trim();
        };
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
