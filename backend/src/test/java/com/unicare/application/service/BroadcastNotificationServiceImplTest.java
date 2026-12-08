package com.unicare.application.service;

import com.unicare.application.dto.request.BroadcastNotificationRequest;
import com.unicare.application.dto.response.BroadcastNotificationResponse;
import com.unicare.application.service.impl.BroadcastNotificationServiceImpl;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.Faculty;
import com.unicare.domain.entity.Notification;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.UserStatus;
import com.unicare.domain.repository.FacultyRepository;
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
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BroadcastNotificationServiceImplTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationRecipientRepository notificationRecipientRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private FacultyRepository facultyRepository;

    private BroadcastNotificationServiceImpl service;

    private User managerUser;
    private User student1;
    private User student2;
    private Faculty facultyCntt;
    private Faculty facultyKtmt;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-06T03:00:00Z"), BroadcastNotificationServiceImpl.VIETNAM_ZONE);
        service = new BroadcastNotificationServiceImpl(
                notificationRepository,
                notificationRecipientRepository,
                userRepository,
                facultyRepository,
                fixedClock
        );

        managerUser = new User("ctsv01", "pwd", "Phòng CTSV", Role.BAN_QUAN_LY, UserStatus.ACTIVE);
        managerUser.setId(1L);

        student1 = new User("24520001", "pwd", "Sinh viên A", Role.SINH_VIEN, UserStatus.ACTIVE);
        student1.setId(10L);

        student2 = new User("24520002", "pwd", "Sinh viên B", Role.SINH_VIEN, UserStatus.ACTIVE);
        student2.setId(11L);

        facultyCntt = new Faculty(1, "CNTT", "Công nghệ Thông tin");
        facultyKtmt = new Faculty(3, "KTMT", "Kỹ thuật Máy tính");
    }

    @Test
    @DisplayName("Phát thông báo Toàn trường (ALL + SENT) tạo recipient cho toàn bộ SV ACTIVE")
    @SuppressWarnings("unchecked")
    void createBroadcast_AllSent_DispatchesToAllActiveStudents() {
        when(userRepository.findByUsername("ctsv01")).thenReturn(Optional.of(managerUser));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification n = inv.getArgument(0);
            n.setId(100L);
            return n;
        });
        when(userRepository.findByRoleAndStatus(Role.SINH_VIEN, UserStatus.ACTIVE))
                .thenReturn(List.of(student1, student2));
        when(notificationRecipientRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        BroadcastNotificationRequest request = BroadcastNotificationRequest.builder()
                .title("Tuần lễ Chăm sóc Sức khỏe Tinh thần")
                .content("Mời các bạn sinh viên tham gia buổi chia sẻ cùng chuyên gia tâm lý.")
                .topic("MENTAL_HEALTH")
                .targetScope("ALL")
                .status("SENT")
                .build();

        BroadcastNotificationResponse response = service.createBroadcast(request, "ctsv01");

        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getType()).isEqualTo("BROADCAST");
        assertThat(response.getTargetScope()).isEqualTo("ALL");
        assertThat(response.getStatus()).isEqualTo("SENT");
        assertThat(response.getRecipientCount()).isEqualTo(2L);
        assertThat(response.getAuthorName()).isEqualTo("Phòng CTSV");

        ArgumentCaptor<List> recipientsCaptor = ArgumentCaptor.forClass(List.class);
        verify(notificationRecipientRepository).saveAll(recipientsCaptor.capture());
        assertThat(recipientsCaptor.getValue()).hasSize(2);
    }

    @Test
    @DisplayName("Phát thông báo theo Khoa (FACULTY) lưu scopeValue phân tách dấu phẩy và gửi đúng SV thuộc Khoa")
    void createBroadcast_FacultyScope_Success() {
        when(userRepository.findByUsername("ctsv01")).thenReturn(Optional.of(managerUser));
        when(facultyRepository.findAllById(any())).thenReturn(List.of(facultyCntt, facultyKtmt));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification n = inv.getArgument(0);
            n.setId(101L);
            return n;
        });
        when(userRepository.findStudentsByRoleAndStatusAndFacultyIds(
                Role.SINH_VIEN, UserStatus.ACTIVE, List.of(1, 3)))
                .thenReturn(List.of(student1));
        when(notificationRecipientRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        BroadcastNotificationRequest request = BroadcastNotificationRequest.builder()
                .title("Thông báo riêng Khoa CNTT & KTMT")
                .content("Lịch tư vấn tâm lý bổ sung.")
                .targetScope("FACULTY")
                .facultyIds(List.of(1, 3, 1))
                .status("SENT")
                .build();

        BroadcastNotificationResponse response = service.createBroadcast(request, "ctsv01");

        assertThat(response.getTargetScope()).isEqualTo("FACULTY");
        assertThat(response.getScopeValue()).isEqualTo("1,3");
        assertThat(response.getFacultyIds()).containsExactly(1, 3);
        assertThat(response.getRecipientCount()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Lưu nháp (DRAFT) không gửi recipient và cho phép cập nhật sang SENT; chặn sửa khi đã SENT")
    void createDraft_AndUpdateToSent_AndBlockEditingSent() {
        when(userRepository.findByUsername("ctsv01")).thenReturn(Optional.of(managerUser));

        Notification draftEntity = Notification.builder()
                .id(200L)
                .type("BROADCAST")
                .title("Nháp cũ")
                .content("Nội dung nháp")
                .targetScope("ALL")
                .status("DRAFT")
                .author(managerUser)
                .build();

        when(notificationRepository.save(any(Notification.class))).thenReturn(draftEntity);
        BroadcastNotificationRequest draftReq = BroadcastNotificationRequest.builder()
                .title("Nháp cũ")
                .content("Nội dung nháp")
                .targetScope("ALL")
                .status("DRAFT")
                .build();

        BroadcastNotificationResponse draftRes = service.createBroadcast(draftReq, "ctsv01");
        assertThat(draftRes.getStatus()).isEqualTo("DRAFT");
        assertThat(draftRes.getRecipientCount()).isZero();
        verify(notificationRecipientRepository, never()).saveAll(anyList());

        when(notificationRepository.findByIdWithAuthor(200L)).thenReturn(Optional.of(draftEntity));
        when(userRepository.findByRoleAndStatus(Role.SINH_VIEN, UserStatus.ACTIVE))
                .thenReturn(List.of(student1));
        when(notificationRecipientRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        BroadcastNotificationRequest publishReq = BroadcastNotificationRequest.builder()
                .title("Bản chính thức")
                .content("Nội dung chính thức")
                .targetScope("ALL")
                .status("SENT")
                .build();

        BroadcastNotificationResponse published = service.updateBroadcast(200L, publishReq, "ctsv01");
        assertThat(published.getStatus()).isEqualTo("SENT");
        assertThat(published.getRecipientCount()).isEqualTo(1L);

        // Chặn sửa khi đã SENT
        assertThatThrownBy(() -> service.updateBroadcast(200L, publishReq, "ctsv01"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("SENT");
    }

    @Test
    @DisplayName("Chặn scope COURSE/CLASS cũ, FACULTY rỗng, khoa không tồn tại và chặn non-BAN_QUAN_LY")
    void validationAndAuthorizationChecks() {
        when(userRepository.findByUsername("sv01")).thenReturn(Optional.of(student1));
        assertThatThrownBy(() -> service.getAllBroadcasts("sv01"))
                .isInstanceOf(AccessDeniedException.class);

        when(userRepository.findByUsername("ctsv01")).thenReturn(Optional.of(managerUser));

        BroadcastNotificationRequest courseReq = BroadcastNotificationRequest.builder()
                .title("Test").content("Test").targetScope("COURSE").build();
        assertThatThrownBy(() -> service.createBroadcast(courseReq, "ctsv01"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("ALL hoặc FACULTY");

        BroadcastNotificationRequest classReq = BroadcastNotificationRequest.builder()
                .title("Test").content("Test").targetScope("CLASS").build();
        assertThatThrownBy(() -> service.createBroadcast(classReq, "ctsv01"))
                .isInstanceOf(BadRequestException.class);

        BroadcastNotificationRequest emptyFacultyReq = BroadcastNotificationRequest.builder()
                .title("Test").content("Test").targetScope("FACULTY").facultyIds(List.of()).build();
        assertThatThrownBy(() -> service.createBroadcast(emptyFacultyReq, "ctsv01"))
                .isInstanceOf(BadRequestException.class);

        when(facultyRepository.findAllById(any())).thenReturn(List.of());
        BroadcastNotificationRequest missingFacultyReq = BroadcastNotificationRequest.builder()
                .title("Test").content("Test").targetScope("FACULTY").facultyIds(List.of(99)).build();
        assertThatThrownBy(() -> service.createBroadcast(missingFacultyReq, "ctsv01"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("getAllBroadcasts gộp đếm recipientCount bằng 1 query GROUP BY, tránh N+1 query")
    void getAllBroadcasts_UsesBatchGroupByQueryWithoutNPlusOne() {
        Notification sent1 = Notification.builder()
                .id(1L).type("BROADCAST").title("TB 1").content("ND 1")
                .targetScope("ALL").status("SENT").author(managerUser).build();
        Notification sent2 = Notification.builder()
                .id(2L).type("BROADCAST").title("TB 2").content("ND 2")
                .targetScope("FACULTY").scopeValue("1,3").status("SENT").author(managerUser).build();
        Notification draft3 = Notification.builder()
                .id(3L).type("BROADCAST").title("Nháp 3").content("ND 3")
                .targetScope("ALL").status("DRAFT").author(managerUser).build();

        when(userRepository.findByUsername("ctsv01")).thenReturn(Optional.of(managerUser));
        when(notificationRepository.findBroadcastNotificationsOrderByCreatedAtDesc())
                .thenReturn(List.of(sent1, sent2, draft3));
        when(notificationRecipientRepository.countRecipientsByNotificationIds(List.of(1L, 2L)))
                .thenReturn(List.of(new Object[]{1L, 120L}, new Object[]{2L, 45L}));

        List<BroadcastNotificationResponse> items = service.getAllBroadcasts("ctsv01");

        assertThat(items).hasSize(3);
        assertThat(items.get(0).getRecipientCount()).isEqualTo(120L);
        assertThat(items.get(1).getRecipientCount()).isEqualTo(45L);
        assertThat(items.get(2).getRecipientCount()).isZero();

        verify(notificationRecipientRepository, times(1)).countRecipientsByNotificationIds(List.of(1L, 2L));
        verify(notificationRecipientRepository, never()).countByNotificationId(anyLong());
    }

    @Test
    @DisplayName("Kiểm tra constructor 4 tham số, getBroadcastById, getAllBroadcasts edge cases và dispatchIfSent edge cases")
    void constructorsGetByIdAndEdgeCases() {
        BroadcastNotificationServiceImpl defaultClockSvc = new BroadcastNotificationServiceImpl(
                notificationRepository, notificationRecipientRepository, userRepository, facultyRepository);
        BroadcastNotificationServiceImpl nullClockSvc = new BroadcastNotificationServiceImpl(
                notificationRepository, notificationRecipientRepository, userRepository, facultyRepository, null);
        assertThat(defaultClockSvc).isNotNull();

        when(userRepository.findByUsername("ctsv01")).thenReturn(Optional.of(managerUser));

        // getAllBroadcasts: null list & empty list & all-DRAFT & null count rows
        when(notificationRepository.findBroadcastNotificationsOrderByCreatedAtDesc()).thenReturn(null);
        assertThat(nullClockSvc.getAllBroadcasts("ctsv01")).isEmpty();

        when(notificationRepository.findBroadcastNotificationsOrderByCreatedAtDesc()).thenReturn(List.of());
        assertThat(nullClockSvc.getAllBroadcasts("ctsv01")).isEmpty();

        Notification sentNoRows = Notification.builder()
                .id(11L).type("BROADCAST").title("T").content("C")
                .targetScope("ALL").status("SENT").author(managerUser).build();
        Notification draftNoId = Notification.builder()
                .id(null).type("BROADCAST").title("D").content("C")
                .targetScope("ALL").status("DRAFT").author(managerUser).build();
        when(notificationRepository.findBroadcastNotificationsOrderByCreatedAtDesc())
                .thenReturn(List.of(sentNoRows, draftNoId));
        when(notificationRecipientRepository.countRecipientsByNotificationIds(List.of(11L)))
                .thenReturn(null);
        List<BroadcastNotificationResponse> resList = nullClockSvc.getAllBroadcasts("ctsv01");
        assertThat(resList).hasSize(2);
        assertThat(resList.get(0).getRecipientCount()).isZero();

        // getBroadcastById: SENT, DRAFT, 404, non-broadcast scope
        when(notificationRepository.findByIdWithAuthor(11L)).thenReturn(Optional.of(sentNoRows));
        when(notificationRecipientRepository.countByNotificationId(11L)).thenReturn(7L);
        assertThat(nullClockSvc.getBroadcastById(11L, "ctsv01").getRecipientCount()).isEqualTo(7L);

        Notification draftEntity = Notification.builder()
                .id(12L).type("BROADCAST").title("D").content("C")
                .targetScope("ALL").status("DRAFT").author(null).build();
        when(notificationRepository.findByIdWithAuthor(12L)).thenReturn(Optional.of(draftEntity));
        assertThat(nullClockSvc.getBroadcastById(12L, "ctsv01").getRecipientCount()).isZero();

        when(notificationRepository.findByIdWithAuthor(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> nullClockSvc.getBroadcastById(999L, "ctsv01"))
                .isInstanceOf(ResourceNotFoundException.class);

        Notification personalNotif = Notification.builder()
                .id(13L).type("PERSONAL").title("P").content("C").targetScope("PERSONAL").status("SENT").build();
        when(notificationRepository.findByIdWithAuthor(13L)).thenReturn(Optional.of(personalNotif));
        assertThatThrownBy(() -> nullClockSvc.getBroadcastById(13L, "ctsv01"))
                .isInstanceOf(BadRequestException.class);

        // updateBroadcast: 404, existing.author == null -> set author, DRAFT -> DRAFT (no dispatch)
        BroadcastNotificationRequest updateDraftReq = BroadcastNotificationRequest.builder()
                .title("Sửa nháp").content("Nội dung").topic("   ").targetScope("ALL").status("DRAFT").build();
        when(notificationRepository.findByIdWithAuthor(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> nullClockSvc.updateBroadcast(999L, updateDraftReq, "ctsv01"))
                .isInstanceOf(ResourceNotFoundException.class);

        when(notificationRepository.findByIdWithAuthor(12L)).thenReturn(Optional.of(draftEntity));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
        BroadcastNotificationResponse updatedDraft = nullClockSvc.updateBroadcast(12L, updateDraftReq, "ctsv01");
        assertThat(updatedDraft.getAuthorName()).isEqualTo("Phòng CTSV");
        assertThat(updatedDraft.getTopic()).isNull();

        // dispatchIfSent: targetUsers == null, empty, duplicate + null userId, default status == SENT when null
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification n = inv.getArgument(0);
            n.setId(50L);
            return n;
        });
        BroadcastNotificationRequest defaultStatusReq = BroadcastNotificationRequest.builder()
                .title("Tiêu đề").content("Nội dung").targetScope("ALL").status(null).build();

        when(userRepository.findByRoleAndStatus(Role.SINH_VIEN, UserStatus.ACTIVE)).thenReturn(null);
        assertThat(nullClockSvc.createBroadcast(defaultStatusReq, "ctsv01").getRecipientCount()).isZero();

        User noIdUser = new User("noid", "p", "No ID", Role.SINH_VIEN, UserStatus.ACTIVE);
        when(userRepository.findByRoleAndStatus(Role.SINH_VIEN, UserStatus.ACTIVE))
                .thenReturn(Arrays.asList(null, noIdUser, student1, student1));
        when(notificationRecipientRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        assertThat(nullClockSvc.createBroadcast(defaultStatusReq, "ctsv01").getRecipientCount()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Validate toàn bộ biên lỗi đầu vào và phân quyền trong BroadcastNotificationServiceImpl")
    void fullValidationAndAuthEdgeBranches() {
        assertThatThrownBy(() -> service.getAllBroadcasts(null)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.getAllBroadcasts("   ")).isInstanceOf(AccessDeniedException.class);

        when(userRepository.findByUsername("unknown")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getAllBroadcasts("unknown")).isInstanceOf(ResourceNotFoundException.class);

        when(userRepository.findByUsername("ctsv01")).thenReturn(Optional.of(managerUser));

        assertThatThrownBy(() -> service.createBroadcast(null, "ctsv01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.createBroadcast(
                BroadcastNotificationRequest.builder().title("   ").content("ND").targetScope("ALL").build(), "ctsv01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.createBroadcast(
                BroadcastNotificationRequest.builder().title("A".repeat(201)).content("ND").targetScope("ALL").build(), "ctsv01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.createBroadcast(
                BroadcastNotificationRequest.builder().title("TD").content("   ").targetScope("ALL").build(), "ctsv01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.createBroadcast(
                BroadcastNotificationRequest.builder().title("TD").content("ND").topic("T".repeat(51)).targetScope("ALL").build(), "ctsv01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.createBroadcast(
                BroadcastNotificationRequest.builder().title("TD").content("ND").targetScope("   ").build(), "ctsv01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.createBroadcast(
                BroadcastNotificationRequest.builder().title("TD").content("ND").targetScope("FACULTY").facultyIds(null).build(), "ctsv01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.createBroadcast(
                BroadcastNotificationRequest.builder().title("TD").content("ND").targetScope("FACULTY").facultyIds(Arrays.asList(1, null)).build(), "ctsv01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.createBroadcast(
                BroadcastNotificationRequest.builder().title("TD").content("ND").targetScope("FACULTY").facultyIds(List.of(0)).build(), "ctsv01"))
                .isInstanceOf(BadRequestException.class);

        when(facultyRepository.findAllById(any())).thenReturn(List.of());
        assertThatThrownBy(() -> service.createBroadcast(
                BroadcastNotificationRequest.builder().title("TD").content("ND").targetScope("FACULTY").facultyIds(List.of(1)).build(), "ctsv01"))
                .isInstanceOf(ResourceNotFoundException.class);

        assertThatThrownBy(() -> service.createBroadcast(
                BroadcastNotificationRequest.builder().title("TD").content("ND").targetScope("ALL").status("PUBLISHED").build(), "ctsv01"))
                .isInstanceOf(BadRequestException.class);

        // Kiểm tra tích hợp gửi email bất đồng bộ khi phát SENT
        EmailNotificationSender emailSender = org.mockito.Mockito.mock(EmailNotificationSender.class);
        BroadcastNotificationServiceImpl mailWiredSvc = new BroadcastNotificationServiceImpl(
                notificationRepository, notificationRecipientRepository, userRepository, facultyRepository
        );
        mailWiredSvc.setEmailNotificationSender(emailSender);

        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification n = inv.getArgument(0);
            n.setId(77L);
            return n;
        });
        when(userRepository.findByRoleAndStatus(Role.SINH_VIEN, UserStatus.ACTIVE)).thenReturn(List.of(student1));
        when(notificationRecipientRepository.saveAll(anyList())).thenReturn(List.of());

        mailWiredSvc.createBroadcast(
                BroadcastNotificationRequest.builder().title("TB Email").content("ND Email").targetScope("ALL").status("SENT").build(),
                "ctsv01"
        );
        verify(emailSender).sendNotificationEmailsAsync(any(Notification.class), anyList());
    }
}
