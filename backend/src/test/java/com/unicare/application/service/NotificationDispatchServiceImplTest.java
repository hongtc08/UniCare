package com.unicare.application.service;

import com.unicare.application.service.impl.NotificationDispatchServiceImpl;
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
import com.unicare.domain.enums.ServiceType;
import com.unicare.domain.enums.UserStatus;
import com.unicare.domain.repository.NotificationRecipientRepository;
import com.unicare.domain.repository.NotificationRepository;
import com.unicare.domain.repository.UserRepository;
import com.unicare.infrastructure.notification.EmailNotificationSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.beans.factory.ObjectProvider;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationDispatchServiceImplTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationRecipientRepository notificationRecipientRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailNotificationSender emailNotificationSender;

    private NotificationDispatchServiceImpl dispatchService;

    private User studentUser;
    private User counselorUser;
    private User otherCounselorUser;
    private User ctsvUser1;
    private User ctsvUser2;
    private Student student;
    private Shift shift;
    private Shift newShiftOtherCounselor;
    private Appointment appointment;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(
                Instant.parse("2026-12-10T03:00:00Z"),
                NotificationDispatchServiceImpl.VIETNAM_ZONE
        );
        dispatchService = new NotificationDispatchServiceImpl(
                notificationRepository,
                notificationRecipientRepository,
                userRepository,
                emailNotificationSender,
                fixedClock
        );

        AtomicLong notifIdSeq = new AtomicLong(100L);
        AtomicLong recipientIdSeq = new AtomicLong(500L);

        lenient().when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification n = inv.getArgument(0);
            if (n.getId() == null) {
                n.setId(notifIdSeq.incrementAndGet());
            }
            return n;
        });
        lenient().when(notificationRecipientRepository.save(any(NotificationRecipient.class))).thenAnswer(inv -> {
            NotificationRecipient r = inv.getArgument(0);
            if (r.getId() == null) {
                r.setId(recipientIdSeq.incrementAndGet());
            }
            return r;
        });
        lenient().when(notificationRecipientRepository.saveAll(anyList())).thenAnswer(inv -> {
            List<NotificationRecipient> list = inv.getArgument(0);
            for (NotificationRecipient r : list) {
                if (r.getId() == null) {
                    r.setId(recipientIdSeq.incrementAndGet());
                }
            }
            return list;
        });

        ctsvUser1 = User.builder()
                .id(30L)
                .username("ctsv01")
                .fullName("Cán bộ CTSV 1")
                .email("ctsv01@uit.edu.vn")
                .role(Role.BAN_QUAN_LY)
                .status(UserStatus.ACTIVE)
                .build();
        ctsvUser2 = User.builder()
                .id(31L)
                .username("ctsv02")
                .fullName("Cán bộ CTSV 2")
                .email("ctsv02@uit.edu.vn")
                .role(Role.BAN_QUAN_LY)
                .status(UserStatus.ACTIVE)
                .build();

        studentUser = User.builder()
                .id(10L)
                .username("24520579")
                .fullName("Tăng Chấn Hồng")
                .email("24520579@gm.uit.edu.vn")
                .role(Role.SINH_VIEN)
                .status(UserStatus.ACTIVE)
                .build();
        student = Student.builder()
                .id(10L)
                .user(studentUser)
                .studentCode("24520579")
                .build();

        counselorUser = User.builder()
                .id(20L)
                .username("cg001")
                .fullName("ThS. Nguyễn Tâm Lý")
                .email("cg001@uit.edu.vn")
                .role(Role.NHAN_VIEN_Y_TE)
                .status(UserStatus.ACTIVE)
                .build();
        MedicalStaff counselorStaff = MedicalStaff.builder()
                .id(20L)
                .user(counselorUser)
                .staffCode("CG001")
                .title("CHUYEN_GIA_TAM_LY")
                .specialty("TAM_LY")
                .build();

        otherCounselorUser = User.builder()
                .id(21L)
                .username("cg002")
                .fullName("ThS. Trần Minh Tâm")
                .email("cg002@uit.edu.vn")
                .role(Role.NHAN_VIEN_Y_TE)
                .status(UserStatus.ACTIVE)
                .build();
        MedicalStaff otherCounselorStaff = MedicalStaff.builder()
                .id(21L)
                .user(otherCounselorUser)
                .staffCode("CG002")
                .title("CHUYEN_GIA_TAM_LY")
                .specialty("TAM_LY")
                .build();

        shift = Shift.builder()
                .id(1L)
                .staff(counselorStaff)
                .shiftDate(LocalDate.of(2026, 12, 15))
                .startTime(LocalTime.of(8, 0))
                .endTime(LocalTime.of(8, 30))
                .shiftType(ServiceType.TU_VAN_TAM_LY)
                .room("P.102 - Phòng tư vấn")
                .maxSlots(1)
                .bookedSlots(1)
                .build();

        newShiftOtherCounselor = Shift.builder()
                .id(2L)
                .staff(otherCounselorStaff)
                .shiftDate(LocalDate.of(2026, 12, 16))
                .startTime(LocalTime.of(14, 0))
                .endTime(LocalTime.of(14, 30))
                .shiftType(ServiceType.TU_VAN_TAM_LY)
                .room("P.205")
                .maxSlots(1)
                .bookedSlots(1)
                .build();

        appointment = Appointment.builder()
                .id(100L)
                .appointmentCode("LH2612100001")
                .student(student)
                .shift(shift)
                .status("CONFIRMED")
                .build();
    }

    @Test
    @DisplayName("notifyAppointmentBooked: Chỉ tạo 1 thông báo In-App cho Sinh viên, kích hoạt Email hook")
    void notifyAppointmentBooked_DispatchesToStudentOnly() {
        dispatchService.notifyAppointmentBooked(appointment);

        ArgumentCaptor<Notification> notifCaptor = ArgumentCaptor.forClass(Notification.class);
        ArgumentCaptor<NotificationRecipient> recipientCaptor = ArgumentCaptor.forClass(NotificationRecipient.class);

        verify(notificationRepository, times(1)).save(notifCaptor.capture());
        verify(notificationRecipientRepository, times(1)).save(recipientCaptor.capture());
        verify(emailNotificationSender, times(1)).sendNotificationEmailsAsync(any(Notification.class), anyList());

        List<Notification> notifs = notifCaptor.getAllValues();
        List<NotificationRecipient> recipients = recipientCaptor.getAllValues();

        assertThat(recipients).hasSize(1);
        assertThat(recipients.get(0).getUser().getId()).isEqualTo(10L);
        assertThat(recipients).allSatisfy(r -> {
            assertThat(r.getIsRead()).isFalse();
            assertThat(r.getIsPushed()).isFalse();
        });

        assertThat(notifs).allSatisfy(n -> {
            assertThat(n.getType()).isEqualTo(NotificationDispatchServiceImpl.TYPE_APPOINTMENT_REMINDER);
            assertThat(n.getTopic()).isEqualTo(NotificationDispatchServiceImpl.TOPIC_APPOINTMENT_BOOKED);
            assertThat(n.getTargetScope()).isEqualTo(NotificationDispatchServiceImpl.SCOPE_PERSONAL);
            assertThat(n.getStatus()).isEqualTo(NotificationDispatchServiceImpl.STATUS_SENT);
            assertThat(n.getContent()).contains("LH2612100001").contains("15/12/2026").contains("08:00 - 08:30");
            assertThat(n.getTitle()).doesNotContain("Bác sĩ").doesNotContain("Đa khoa");
            assertThat(n.getContent()).doesNotContain("Bác sĩ").doesNotContain("Đa khoa");
        });
        assertThat(notifs.get(0).getContent()).contains("Chuyên gia tâm lý ThS. Nguyễn Tâm Lý");
    }

    @Test
    @DisplayName("notifyAppointmentCanceled: Chỉ gửi cho Sinh viên với cả 3 actor STUDENT, DOCTOR, MANAGER")
    void notifyAppointmentCanceled_AllActors() {
        // 1. STUDENT -> Chỉ Sinh viên
        dispatchService.notifyAppointmentCanceled(appointment, "STUDENT", "Bận lịch thi");
        ArgumentCaptor<NotificationRecipient> studentActorRecipients = ArgumentCaptor.forClass(NotificationRecipient.class);
        verify(notificationRecipientRepository, times(1)).save(studentActorRecipients.capture());
        assertThat(studentActorRecipients.getAllValues())
                .extracting(r -> r.getUser().getId())
                .containsExactly(10L);

        // 2. DOCTOR -> Chỉ Sinh viên
        dispatchService.notifyAppointmentCanceled(appointment, "DOCTOR", "Bận công tác đột xuất");
        ArgumentCaptor<Notification> doctorActorNotifs = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(2)).save(doctorActorNotifs.capture());
        Notification lastDoctorNotif = doctorActorNotifs.getAllValues().get(1);
        assertThat(lastDoctorNotif.getContent()).contains("Chuyên gia tâm lý").contains("Bận công tác đột xuất");

        // 3. MANAGER (Phòng CTSV) -> Chỉ Sinh viên
        dispatchService.notifyAppointmentCanceled(appointment, "MANAGER", "Điều phối lại phòng");
        verify(notificationRepository, times(3)).save(any(Notification.class));
        ArgumentCaptor<NotificationRecipient> allRecipients = ArgumentCaptor.forClass(NotificationRecipient.class);
        verify(notificationRecipientRepository, times(3)).save(allRecipients.capture());
        List<NotificationRecipient> captured = allRecipients.getAllValues();
        assertThat(captured).extracting(r -> r.getUser().getId()).containsExactly(10L, 10L, 10L);
        assertThat(captured.get(2).getNotification().getContent()).contains("Phòng CTSV").contains("Điều phối lại phòng");
    }

    @Test
    @DisplayName("notifyAppointmentRescheduled: Hiển thị khung giờ cũ -> mới và chỉ gửi cho Sinh viên")
    void notifyAppointmentRescheduled_StudentOnlyAcrossAllActors() {
        appointment.setShift(newShiftOtherCounselor);

        // MANAGER dời sang chuyên gia mới -> chỉ báo Sinh viên (10L)
        dispatchService.notifyAppointmentRescheduled(appointment, shift, "MANAGER", "Hỗ trợ đổi lịch");

        ArgumentCaptor<NotificationRecipient> recipientCaptor = ArgumentCaptor.forClass(NotificationRecipient.class);
        verify(notificationRecipientRepository, times(1)).save(recipientCaptor.capture());
        List<NotificationRecipient> recipients = recipientCaptor.getAllValues();
        assertThat(recipients).extracting(r -> r.getUser().getId()).containsExactly(10L);
        assertThat(recipients.get(0).getNotification().getTopic())
                .isEqualTo(NotificationDispatchServiceImpl.TOPIC_APPOINTMENT_RESCHEDULED);
        assertThat(recipients.get(0).getNotification().getContent())
                .contains("15/12/2026 (08:00 - 08:30)")
                .contains("16/12/2026 (14:00 - 14:30)")
                .contains("Phòng CTSV")
                .contains("Hỗ trợ đổi lịch");

        // DOCTOR & STUDENT dời lịch -> chỉ báo Sinh viên
        dispatchService.notifyAppointmentRescheduled(appointment, shift, "DOCTOR", null);
        dispatchService.notifyAppointmentRescheduled(appointment, shift, "STUDENT", "Đổi giờ học");
        verify(notificationRecipientRepository, times(3)).save(any(NotificationRecipient.class));
    }

    @Test
    @DisplayName("notifyAppointmentReminder2Hours: Nhắc lịch trước 2 giờ cho Sinh viên")
    void notifyAppointmentReminder2Hours_DispatchesToStudentOnly() {
        dispatchService.notifyAppointmentReminder2Hours(appointment);

        ArgumentCaptor<Notification> notifCaptor = ArgumentCaptor.forClass(Notification.class);
        ArgumentCaptor<NotificationRecipient> recipientCaptor = ArgumentCaptor.forClass(NotificationRecipient.class);

        verify(notificationRepository, times(1)).save(notifCaptor.capture());
        verify(notificationRecipientRepository, times(1)).save(recipientCaptor.capture());

        Notification notif = notifCaptor.getValue();
        assertThat(notif.getTopic()).isEqualTo(NotificationDispatchServiceImpl.TOPIC_APPOINTMENT_REMINDER_2H);
        assertThat(notif.getTitle()).contains("2 giờ").contains("LH2612100001");
        assertThat(notif.getContent()).contains("15/12/2026").contains("08:00 - 08:30").contains("Chuyên gia tâm lý");
        assertThat(recipientCaptor.getValue().getUser().getId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("Lỗi EmailNotificationSender hoặc dữ liệu null/dài không làm thất bại lưu In-App")
    void edgeCases_EmailFailureAndNullInputs() {
        doThrow(new RuntimeException("SMTP down"))
                .when(emailNotificationSender).sendNotificationEmailsAsync(any(Notification.class), anyList());

        appointment.setAppointmentCode("A".repeat(250));
        assertThatCode(() -> dispatchService.notifyAppointmentReminder2Hours(appointment)).doesNotThrowAnyException();

        ArgumentCaptor<Notification> notifCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(1)).save(notifCaptor.capture());
        assertThat(notifCaptor.getValue().getTitle().length()).isLessThanOrEqualTo(200);

        dispatchService.notifyAppointmentBooked(null);
        dispatchService.notifyAppointmentCanceled(null, "STUDENT", "x");
        dispatchService.notifyAppointmentRescheduled(null, shift, "STUDENT", "x");
        dispatchService.notifyAppointmentReminder2Hours(null);

        // Appointment không có user
        Appointment orphan = Appointment.builder().id(99L).build();
        dispatchService.notifyAppointmentReminder2Hours(orphan);
        verify(notificationRepository, times(1)).save(any(Notification.class));

        // Constructor 2 tham số không có email sender
        NotificationDispatchServiceImpl noEmailService = new NotificationDispatchServiceImpl(
                notificationRepository, notificationRecipientRepository
        );
        noEmailService.notifyAppointmentCanceled(appointment, "UNKNOWN_ACTOR", " ");
        verify(notificationRecipientRepository, times(2)).save(any(NotificationRecipient.class));
        verify(emailNotificationSender, times(1)).sendNotificationEmailsAsync(any(), anyList());

        // Kiểm tra không bỏ qua nếu emailSender null
        verify(notificationRepository, times(2)).save(any(Notification.class));
        verify(notificationRepository, never()).delete(any());
    }

    @Test
    @DisplayName("notifyCounselingCompleted: Gửi thông báo cho Sinh viên và tóm tắt ẩn bệnh án cho Phòng CTSV")
    void notifyCounselingCompleted_DispatchesToStudentAndCtsvWithoutSensitiveClinicalNotes() {
        MedicalCheckup checkup = MedicalCheckup.builder()
                .id(77L)
                .checkupCode("PK26120077")
                .student(student)
                .staff(shift.getStaff())
                .appointment(appointment)
                .symptoms("Triệu chứng mất ngủ kéo dài nhạy cảm")
                .diagnosisNotes("Chẩn đoán rối loạn lo âu mức nặng nhạy cảm")
                .treatmentSuggestions("Tập hít thở sâu mỗi tối")
                .priorityLevel("HIGH")
                .schoolSupportSuggestion("Đề xuất xem xét gia hạn deadline đồ án")
                .status("COMPLETED")
                .build();

        when(userRepository.findByRoleAndStatus(Role.BAN_QUAN_LY, UserStatus.ACTIVE))
                .thenReturn(List.of(ctsvUser1, ctsvUser2, ctsvUser1));

        dispatchService.notifyCounselingCompleted(checkup);

        ArgumentCaptor<Notification> notifCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(2)).save(notifCaptor.capture());

        Notification studentNotif = notifCaptor.getAllValues().get(0);
        Notification ctsvNotif = notifCaptor.getAllValues().get(1);

        assertThat(studentNotif.getType()).isEqualTo(NotificationDispatchServiceImpl.TYPE_COUNSELING_RESULT);
        assertThat(studentNotif.getTopic()).isEqualTo(NotificationDispatchServiceImpl.TOPIC_COUNSELING_COMPLETED);
        assertThat(studentNotif.getContent()).contains("LH2612100001").contains("ThS. Nguyễn Tâm Lý");

        assertThat(ctsvNotif.getType()).isEqualTo(NotificationDispatchServiceImpl.TYPE_COUNSELING_RESULT);
        assertThat(ctsvNotif.getTopic()).isEqualTo(NotificationDispatchServiceImpl.TOPIC_COUNSELING_RESULT_CTSV);
        assertThat(ctsvNotif.getContent())
                .contains("LH2612100001")
                .contains("Tăng Chấn Hồng (24520579)")
                .contains("Cao (HIGH)")
                .contains("Đề xuất xem xét gia hạn deadline đồ án")
                .doesNotContain("Triệu chứng mất ngủ kéo dài nhạy cảm")
                .doesNotContain("Chẩn đoán rối loạn lo âu mức nặng nhạy cảm");

        verify(notificationRecipientRepository, times(1)).save(any(NotificationRecipient.class));
        ArgumentCaptor<List<NotificationRecipient>> batchCaptor = ArgumentCaptor.forClass(List.class);
        verify(notificationRecipientRepository, times(1)).saveAll(batchCaptor.capture());
        assertThat(batchCaptor.getValue())
                .extracting(r -> r.getUser().getId())
                .containsExactly(30L, 31L);
        verify(emailNotificationSender, times(2)).sendNotificationEmailsAsync(any(Notification.class), anyList());
    }

    @Test
    @DisplayName("notifyHandbookReviewed: Gửi thông báo duyệt và từ chối bài Cẩm nang cho Bác sĩ tác giả")
    void notifyHandbookReviewed_ApprovedAndRejected() {
        Handbook handbook = Handbook.builder()
                .id(55L)
                .title("Kỹ thuật hít thở giảm căng thẳng")
                .topic("STRESS_MANAGEMENT")
                .content("Nội dung")
                .build();

        dispatchService.notifyHandbookReviewed(handbook, counselorUser, true, null);
        dispatchService.notifyHandbookReviewed(handbook, counselorUser, false, "Thiếu nguồn tham khảo chuyên môn");
        dispatchService.notifyHandbookReviewed(null, counselorUser, true, null);
        dispatchService.notifyHandbookReviewed(handbook, null, true, null);
        dispatchService.notifyHandbookReviewed(handbook, User.builder().build(), true, null);

        Handbook blankTitleHandbook = Handbook.builder().id(56L).title("   ").build();
        dispatchService.notifyHandbookReviewed(blankTitleHandbook, counselorUser, false, "   ");

        ArgumentCaptor<Notification> notifCaptor = ArgumentCaptor.forClass(Notification.class);
        ArgumentCaptor<NotificationRecipient> recipientCaptor = ArgumentCaptor.forClass(NotificationRecipient.class);

        verify(notificationRepository, times(3)).save(notifCaptor.capture());
        verify(notificationRecipientRepository, times(3)).save(recipientCaptor.capture());

        List<Notification> notifs = notifCaptor.getAllValues();
        assertThat(notifs.get(0).getType()).isEqualTo(NotificationDispatchServiceImpl.TYPE_HANDBOOK_REVIEW);
        assertThat(notifs.get(0).getTopic()).isEqualTo(NotificationDispatchServiceImpl.TOPIC_HANDBOOK_APPROVED);
        assertThat(notifs.get(0).getTitle()).contains("duyệt đăng");
        assertThat(notifs.get(0).getContent()).contains("Kỹ thuật hít thở giảm căng thẳng");

        assertThat(notifs.get(1).getTopic()).isEqualTo(NotificationDispatchServiceImpl.TOPIC_HANDBOOK_REJECTED);
        assertThat(notifs.get(1).getTitle()).contains("cần chỉnh sửa");
        assertThat(notifs.get(1).getContent()).contains("Thiếu nguồn tham khảo chuyên môn");
        assertThat(notifs.get(2).getTopic()).isEqualTo(NotificationDispatchServiceImpl.TOPIC_HANDBOOK_REJECTED);
        assertThat(notifs.get(2).getContent()).contains("#56").contains("Không nêu lý do");
        assertThat(recipientCaptor.getAllValues())
                .extracting(r -> r.getUser().getId())
                .containsExactly(20L, 20L, 20L);
    }

    @Test
    @DisplayName("notifyHandbookSubmitted: Gửi thông báo cho Phòng CTSV khi Bác sĩ nộp mới hoặc gửi duyệt lại bài Cẩm nang")
    @SuppressWarnings("unchecked")
    void notifyHandbookSubmitted_NewResubmitAndEdgeCases() {
        Handbook handbook = Handbook.builder()
                .id(60L)
                .title("Cách ngủ ngon mùa thi")
                .topic("SLEEP_HYGIENE")
                .content("Nội dung")
                .build();

        // Edge cases không gửi thông báo
        dispatchService.notifyHandbookSubmitted(null, counselorUser, false);
        NotificationDispatchServiceImpl noUserRepoService = new NotificationDispatchServiceImpl(
                notificationRepository, notificationRecipientRepository);
        noUserRepoService.notifyHandbookSubmitted(handbook, counselorUser, false);

        when(userRepository.findByRoleAndStatus(Role.BAN_QUAN_LY, UserStatus.ACTIVE)).thenReturn(null);
        dispatchService.notifyHandbookSubmitted(handbook, counselorUser, false);
        when(userRepository.findByRoleAndStatus(Role.BAN_QUAN_LY, UserStatus.ACTIVE)).thenReturn(Collections.emptyList());
        dispatchService.notifyHandbookSubmitted(handbook, counselorUser, false);
        verify(notificationRepository, never()).save(any(Notification.class));

        // Gửi mới & gửi duyệt lại tới nhiều tài khoản CTSV (khử trùng lặp)
        when(userRepository.findByRoleAndStatus(Role.BAN_QUAN_LY, UserStatus.ACTIVE))
                .thenReturn(List.of(ctsvUser1, ctsvUser2, ctsvUser1));

        dispatchService.notifyHandbookSubmitted(handbook, counselorUser, false);
        dispatchService.notifyHandbookSubmitted(
                Handbook.builder().id(61L).title("   ").build(),
                User.builder().fullName("   ").build(),
                true
        );
        dispatchService.notifyHandbookSubmitted(handbook, null, true);

        ArgumentCaptor<Notification> notifCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(3)).save(notifCaptor.capture());

        List<Notification> notifs = notifCaptor.getAllValues();
        assertThat(notifs.get(0).getType()).isEqualTo(NotificationDispatchServiceImpl.TYPE_HANDBOOK_REVIEW);
        assertThat(notifs.get(0).getTopic()).isEqualTo(NotificationDispatchServiceImpl.TOPIC_HANDBOOK_SUBMITTED);
        assertThat(notifs.get(0).getTitle()).contains("mới chờ duyệt");
        assertThat(notifs.get(0).getContent()).contains("ThS. Nguyễn Tâm Lý").contains("Cách ngủ ngon mùa thi");

        assertThat(notifs.get(1).getTopic()).isEqualTo(NotificationDispatchServiceImpl.TOPIC_HANDBOOK_SUBMITTED);
        assertThat(notifs.get(1).getTitle()).contains("gửi duyệt lại");
        assertThat(notifs.get(1).getContent()).contains("Chuyên gia tâm lý").contains("#61");

        assertThat(notifs.get(2).getContent()).contains("Chuyên gia tâm lý").contains("Cách ngủ ngon mùa thi");

        ArgumentCaptor<List<NotificationRecipient>> batchCaptor = ArgumentCaptor.forClass(List.class);
        verify(notificationRecipientRepository, times(3)).saveAll(batchCaptor.capture());
        assertThat(batchCaptor.getValue())
                .extracting(r -> r.getUser().getId())
                .containsExactly(30L, 31L);
        verify(emailNotificationSender, times(3)).sendNotificationEmailsAsync(any(Notification.class), anyList());
    }

    @Test
    @DisplayName("Bao phủ các nhánh biên constructor, actor alias, student/shift/priority fallback và CTSV batch edge cases")
    @SuppressWarnings("unchecked")
    void fullBranchCoverageForConstructorsAndDispatchEdgeCases() {
        // 1. @Autowired constructor với ObjectProvider non-null & null
        ObjectProvider<UserRepository> userRepoProvider = mock(ObjectProvider.class);
        ObjectProvider<EmailNotificationSender> emailProvider = mock(ObjectProvider.class);
        when(userRepoProvider.getIfAvailable()).thenReturn(userRepository);
        when(emailProvider.getIfAvailable()).thenReturn(emailNotificationSender);
        NotificationDispatchServiceImpl autowiredSvc = new NotificationDispatchServiceImpl(
                notificationRepository, notificationRecipientRepository, userRepoProvider, emailProvider);
        NotificationDispatchServiceImpl nullProviderSvc = new NotificationDispatchServiceImpl(
                notificationRepository, notificationRecipientRepository, (ObjectProvider<UserRepository>) null, null);
        NotificationDispatchServiceImpl nullClockSvc = new NotificationDispatchServiceImpl(
                notificationRepository, notificationRecipientRepository, emailNotificationSender, null);
        assertThat(autowiredSvc).isNotNull();

        // 2. Actor aliases SINH_VIEN / NHAN_VIEN_Y_TE / BAN_QUAN_LY / UNKNOWN & blank reason & appointment id fallback
        Appointment minimalApp = Appointment.builder()
                .id(88L)
                .appointmentCode("  ")
                .student(Student.builder().id(10L).user(studentUser).build())
                .shift(Shift.builder().startTime(LocalTime.of(9, 0)).endTime(null).room("  ").build())
                .build();
        autowiredSvc.notifyAppointmentRescheduled(minimalApp, null, "UNKNOWN_ACTOR", "  ");
        autowiredSvc.notifyAppointmentRescheduled(minimalApp, null, null, null);
        autowiredSvc.notifyAppointmentCanceled(minimalApp, "SINH_VIEN", null);
        autowiredSvc.notifyAppointmentCanceled(minimalApp, "NHAN_VIEN_Y_TE", "Bận");
        autowiredSvc.notifyAppointmentCanceled(minimalApp, "BAN_QUAN_LY", "Đổi lịch");

        Appointment noIdOrCodeApp = Appointment.builder()
                .student(student)
                .shift(Shift.builder().shiftDate(LocalDate.of(2026, 12, 20)).build())
                .build();
        autowiredSvc.notifyAppointmentBooked(noIdOrCodeApp);

        // 3. notifyCounselingCompleted: null checkup, null userRepository, null/empty/invalid ctsvUsers
        dispatchService.notifyCounselingCompleted(null);
        nullProviderSvc.notifyCounselingCompleted(MedicalCheckup.builder().id(1L).build());
        nullClockSvc.notifyCounselingCompleted(MedicalCheckup.builder().checkupCode("PK1").build());

        when(userRepository.findByRoleAndStatus(Role.BAN_QUAN_LY, UserStatus.ACTIVE)).thenReturn(null);
        dispatchService.notifyCounselingCompleted(MedicalCheckup.builder().id(2L).student(student).build());

        when(userRepository.findByRoleAndStatus(Role.BAN_QUAN_LY, UserStatus.ACTIVE)).thenReturn(Collections.emptyList());
        dispatchService.notifyCounselingCompleted(MedicalCheckup.builder().id(3L).student(student).build());

        // ctsvUsers chứa phần tử null và user không có id -> skip dispatch
        when(userRepository.findByRoleAndStatus(Role.BAN_QUAN_LY, UserStatus.ACTIVE))
                .thenReturn(Arrays.asList(null, User.builder().username("noid").build()));
        dispatchService.notifyCounselingCompleted(MedicalCheckup.builder().id(4L).student(student).build());

        // 4. Bao phủ toàn bộ formatPriorityLevel, resolveStudentLabel, resolveCounselorNameFromCheckup, resolveCounselingDisplayCode
        when(userRepository.findByRoleAndStatus(Role.BAN_QUAN_LY, UserStatus.ACTIVE))
                .thenReturn(List.of(ctsvUser1, ctsvUser2));

        // saveAll trả về empty -> fallback sang recipientsToSave + email failure trong batch
        when(notificationRecipientRepository.saveAll(anyList())).thenReturn(Collections.emptyList());
        doThrow(new RuntimeException("Batch SMTP error"))
                .when(emailNotificationSender).sendNotificationEmailsAsync(any(Notification.class), anyList());

        Student nameOnlyStudent = Student.builder()
                .user(User.builder().id(11L).fullName("Nguyễn Văn A").build())
                .studentCode("  ")
                .build();
        Student codeOnlyStudent = Student.builder()
                .user(User.builder().id(12L).fullName("  ").build())
                .studentCode("24520001")
                .build();
        Student blankStudent = Student.builder().user(null).studentCode(null).build();

        dispatchService.notifyCounselingCompleted(MedicalCheckup.builder()
                .id(5L).checkupCode("PK5").student(nameOnlyStudent)
                .staff(MedicalStaff.builder().user(User.builder().fullName(" ").build()).build())
                .appointment(Appointment.builder().appointmentCode(" ").shift(shift).build())
                .priorityLevel("LOW").schoolSupportSuggestion("  ").build());

        dispatchService.notifyCounselingCompleted(MedicalCheckup.builder()
                .id(6L).checkupCode(" ").student(codeOnlyStudent)
                .staff(null).appointment(null)
                .priorityLevel("MEDIUM").schoolSupportSuggestion("Hỗ trợ").build());

        dispatchService.notifyCounselingCompleted(MedicalCheckup.builder()
                .id(null).checkupCode(null).student(blankStudent)
                .priorityLevel("CRITICAL").build());

        dispatchService.notifyCounselingCompleted(MedicalCheckup.builder()
                .id(7L).student(null).priorityLevel("CUSTOM_URGENT").build());

        dispatchService.notifyCounselingCompleted(MedicalCheckup.builder()
                .id(8L).student(student).priorityLevel("   ").build());

        ArgumentCaptor<Notification> allSaved = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, atLeastOnce()).save(allSaved.capture());
        assertThat(allSaved.getAllValues())
                .extracting(Notification::getContent)
                .anySatisfy(c -> assertThat(c).contains("Thấp (LOW)").contains("Không có đề xuất hỗ trợ thêm"))
                .anySatisfy(c -> assertThat(c).contains("Trung bình (MEDIUM)").contains("#6"))
                .anySatisfy(c -> assertThat(c).contains("Khẩn cấp (CRITICAL)").contains("N/A"))
                .anySatisfy(c -> assertThat(c).contains("CUSTOM_URGENT"))
                .anySatisfy(c -> assertThat(c).contains("Chưa phân loại"));
    }
}
