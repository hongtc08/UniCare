package com.unicare.application.service;

import com.unicare.application.dto.HandbookSectionDto;
import com.unicare.application.dto.request.HandbookRequest;
import com.unicare.application.dto.response.HandbookResponse;
import com.unicare.application.service.impl.HandbookServiceImpl;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.Handbook;
import com.unicare.domain.entity.ManagementStaff;
import com.unicare.domain.entity.Notification;
import com.unicare.domain.entity.NotificationRecipient;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.UserStatus;
import com.unicare.domain.repository.HandbookRepository;
import com.unicare.domain.repository.ManagementStaffRepository;
import com.unicare.domain.repository.NotificationRecipientRepository;
import com.unicare.domain.repository.NotificationRepository;
import com.unicare.domain.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HandbookServiceImplTest {

    @Mock
    private HandbookRepository handbookRepository;

    @Mock
    private ManagementStaffRepository managementStaffRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationRecipientRepository notificationRecipientRepository;

    private HandbookServiceImpl handbookService;

    private User adminUser;
    private User doctorUser;
    private User otherDoctorUser;
    private User studentUser;
    private ManagementStaff managementStaff;
    private Handbook pendingHandbook;
    private Handbook rejectedHandbook;
    private Handbook publishedHandbook;
    private Handbook hiddenHandbook;

    @BeforeEach
    void setUp() {
        handbookService = new HandbookServiceImpl(
                handbookRepository,
                managementStaffRepository,
                userRepository,
                notificationRepository,
                notificationRecipientRepository
        );

        adminUser = new User("admin01", "pwd", "Cán bộ CTSV", Role.BAN_QUAN_LY, UserStatus.ACTIVE);
        adminUser.setId(1L);

        studentUser = new User("24520579", "pwd", "Sinh viên A", Role.SINH_VIEN, UserStatus.ACTIVE);
        studentUser.setId(2L);

        doctorUser = new User("bs01", "pwd", "ThS. Nguyễn Tâm Lý", Role.NHAN_VIEN_Y_TE, UserStatus.ACTIVE);
        doctorUser.setId(3L);

        otherDoctorUser = new User("bs02", "pwd", "ThS. Trần Chuyên Gia", Role.NHAN_VIEN_Y_TE, UserStatus.ACTIVE);
        otherDoctorUser.setId(4L);

        managementStaff = ManagementStaff.builder()
                .id(1L)
                .user(adminUser)
                .staffCode("admin01")
                .build();

        pendingHandbook = Handbook.builder()
                .id(9L)
                .title("Quản lý căng thẳng mùa thi")
                .content("Nội dung bài viết chờ duyệt...")
                .topic("STRESS_MANAGEMENT")
                .status("PENDING")
                .author(doctorUser)
                .build();

        rejectedHandbook = Handbook.builder()
                .id(12L)
                .title("Cân bằng cảm xúc")
                .content("Nội dung cần bổ sung ví dụ thực tế...")
                .topic("EMOTION_BALANCE")
                .status("REJECTED")
                .author(doctorUser)
                .publisher(managementStaff)
                .publishedAt(OffsetDateTime.now())
                .rejectReason("Cần bổ sung nguồn tham khảo uy tín")
                .build();

        publishedHandbook = Handbook.builder()
                .id(10L)
                .title("Kỹ thuật hít thở 4-7-8 giảm lo âu")
                .content("Hướng dẫn chi tiết cách thực hành hít thở thư giãn...")
                .topic("ANXIETY_COPING")
                .status("PUBLISHED")
                .publishedAt(OffsetDateTime.now())
                .publisher(managementStaff)
                .author(doctorUser)
                .build();

        hiddenHandbook = Handbook.builder()
                .id(11L)
                .title("Bài nháp cải thiện giấc ngủ")
                .content("Nội dung đang ẩn...")
                .topic("SLEEP_HYGIENE")
                .status("HIDDEN")
                .publishedAt(OffsetDateTime.now())
                .publisher(managementStaff)
                .author(doctorUser)
                .build();

        lenient().when(managementStaffRepository.save(any(ManagementStaff.class))).thenAnswer(inv -> {
            ManagementStaff staff = inv.getArgument(0);
            if (staff.getId() == null && staff.getUser() != null) {
                staff.setId(staff.getUser().getId());
            }
            return staff;
        });
        lenient().when(handbookRepository.save(any(Handbook.class))).thenAnswer(inv -> {
            Handbook h = inv.getArgument(0);
            if (h.getId() == null) {
                h.setId(100L);
            }
            return h;
        });
        lenient().when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification n = inv.getArgument(0);
            if (n.getId() == null) {
                n.setId(500L);
            }
            return n;
        });
        lenient().when(notificationRecipientRepository.save(any(NotificationRecipient.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("Public - Chỉ trả về bài viết PUBLISHED, chặn PENDING / REJECTED / HIDDEN (404)")
    void publicHandbooks_OnlyPublished() {
        when(handbookRepository.searchHandbooks("hít thở", "ANXIETY_COPING", "PUBLISHED"))
                .thenReturn(List.of(publishedHandbook));

        List<HandbookResponse> results = handbookService.getPublishedHandbooks("  hít thở  ", "anxiety_coping");
        assertThat(results).hasSize(1);
        assertThat(results.get(0).getAuthorName()).isEqualTo("ThS. Nguyễn Tâm Lý");
        assertThat(results.get(0).getPublisherName()).isEqualTo("Cán bộ CTSV");
        assertThat(results.get(0).getReviewedByName()).isEqualTo("Cán bộ CTSV");
        assertThat(results.get(0).getReviewedAt()).isEqualTo(publishedHandbook.getPublishedAt());

        when(handbookRepository.findByIdWithPublisher(10L)).thenReturn(Optional.of(publishedHandbook));
        assertThat(handbookService.getPublishedHandbookById(10L).getId()).isEqualTo(10L);

        when(handbookRepository.findByIdWithPublisher(9L)).thenReturn(Optional.of(pendingHandbook));
        assertThatThrownBy(() -> handbookService.getPublishedHandbookById(9L))
                .isInstanceOf(ResourceNotFoundException.class);

        when(handbookRepository.findByIdWithPublisher(11L)).thenReturn(Optional.of(hiddenHandbook));
        assertThatThrownBy(() -> handbookService.getPublishedHandbookById(11L))
                .isInstanceOf(ResourceNotFoundException.class);

        when(handbookRepository.findByIdWithPublisher(12L)).thenReturn(Optional.of(rejectedHandbook));
        assertThatThrownBy(() -> handbookService.getPublishedHandbookById(12L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Doctor - Tạo bài mới mặc định PENDING, xem danh sách của mình và sửa bài REJECTED gửi duyệt lại")
    void doctorCreateListAndUpdateHandbook_Success() {
        when(userRepository.findByUsername("bs01")).thenReturn(Optional.of(doctorUser));

        List<HandbookSectionDto> sections = List.of(
                HandbookSectionDto.builder().type("text").text("  Căng thẳng kéo dài ảnh hưởng giấc ngủ.  ").build(),
                HandbookSectionDto.builder()
                        .type("image")
                        .imageUrl("https://res.cloudinary.com/demo/image/upload/v1/breathing.jpg")
                        .imageCaption("Hít thở 4-7-8")
                        .build()
        );
        HandbookRequest createReq = HandbookRequest.builder()
                .title("  Cẩm nang ngủ ngon  ")
                .topic("sleep_hygiene")
                .coverImageUrl("https://legacy-cover.example.com/ignored.jpg")
                .sections(sections)
                .build();

        ArgumentCaptor<Handbook> savedCaptor = ArgumentCaptor.forClass(Handbook.class);
        HandbookResponse created = handbookService.createDoctorHandbook(createReq, "bs01");
        verify(handbookRepository).save(savedCaptor.capture());
        assertThat(savedCaptor.getValue().getCoverImageUrl()).isNull();
        assertThat(created.getId()).isEqualTo(100L);
        assertThat(created.getStatus()).isEqualTo("PENDING");
        assertThat(created.getAuthorId()).isEqualTo(3L);
        assertThat(created.getAuthorName()).isEqualTo("ThS. Nguyễn Tâm Lý");
        assertThat(created.getPublisherId()).isNull();
        assertThat(created.getPublishedAt()).isNull();
        // Response vẫn fallback ảnh minh họa đầu tiên từ sections cho FE thumbnail
        assertThat(created.getCoverImageUrl()).isEqualTo("https://res.cloudinary.com/demo/image/upload/v1/breathing.jpg");
        assertThat(created.getBlocks()).hasSize(2);

        // Bài cũ đã lưu coverImageUrl vẫn đọc được trong response để FE fallback an toàn
        Handbook legacyCoverArticle = Handbook.builder()
                .id(18L)
                .title("Bài viết cũ có ảnh bìa")
                .content("Nội dung thuần văn bản không có ảnh inline.")
                .coverImageUrl("https://old-cover.example.com/legacy.jpg")
                .topic("RELAXATION")
                .status("PUBLISHED")
                .publishedAt(OffsetDateTime.now())
                .publisher(managementStaff)
                .author(doctorUser)
                .build();
        when(handbookRepository.findByIdWithPublisher(18L)).thenReturn(Optional.of(legacyCoverArticle));
        assertThat(handbookService.getPublishedHandbookById(18L).getCoverImageUrl())
                .isEqualTo("https://old-cover.example.com/legacy.jpg");

        // Xem danh sách bài của chính mình
        when(handbookRepository.searchHandbooksByAuthor(3L, "", "EMOTION_BALANCE", "REJECTED"))
                .thenReturn(List.of(rejectedHandbook));
        List<HandbookResponse> myRejected = handbookService.getDoctorHandbooks("bs01", null, "emotion_balance", "rejected");
        assertThat(myRejected).hasSize(1);
        assertThat(myRejected.get(0).getRejectReason()).contains("nguồn tham khảo");

        when(handbookRepository.findByIdWithPublisher(12L)).thenReturn(Optional.of(rejectedHandbook));
        assertThat(handbookService.getDoctorHandbookById(12L, "bs01").getId()).isEqualTo(12L);

        // Sửa bài REJECTED -> tự chuyển về PENDING và xóa rejectReason cũ
        HandbookRequest resubmitReq = HandbookRequest.builder()
                .title("Cân bằng cảm xúc (Bản sửa)")
                .content("Đã bổ sung đầy đủ trích dẫn khoa học.")
                .topic("EMOTION_BALANCE")
                .build();
        HandbookResponse resubmitted = handbookService.updateDoctorHandbook(12L, resubmitReq, "bs01");
        assertThat(resubmitted.getStatus()).isEqualTo("PENDING");
        assertThat(resubmitted.getRejectReason()).isNull();
        assertThat(resubmitted.getPublisherId()).isNull();
        assertThat(resubmitted.getPublishedAt()).isNull();

        // Sửa bài đã PUBLISHED (có ảnh bìa cũ) -> tự chuyển về PENDING, xóa coverImageUrl/publisher/publishedAt
        publishedHandbook.setCoverImageUrl("https://old-cover.example.com/cover.jpg");
        when(handbookRepository.findByIdWithPublisher(10L)).thenReturn(Optional.of(publishedHandbook));
        HandbookRequest editPublishedReq = HandbookRequest.builder()
                .title("Kỹ thuật hít thở 4-7-8 (Cập nhật)")
                .content("Bổ sung hướng dẫn thực hành chi tiết hơn.")
                .coverImageUrl("https://should-be-ignored.example.com/new.jpg")
                .topic("ANXIETY_COPING")
                .build();
        HandbookResponse editedPublished = handbookService.updateDoctorHandbook(10L, editPublishedReq, "bs01");
        assertThat(editedPublished.getStatus()).isEqualTo("PENDING");
        assertThat(editedPublished.getCoverImageUrl()).isNull();
        assertThat(publishedHandbook.getCoverImageUrl()).isNull();
        assertThat(editedPublished.getPublisherId()).isNull();
        assertThat(editedPublished.getPublishedAt()).isNull();
        assertThat(editedPublished.getRejectReason()).isNull();
    }

    @Test
    @DisplayName("Doctor - Chặn sai vai trò, chặn sửa/xem bài người khác và chặn sửa bài đang HIDDEN")
    void doctorHandbook_AuthorizationAndStateGuards() {
        HandbookRequest validReq = HandbookRequest.builder()
                .title("Tiêu đề").content("Nội dung").topic("RELAXATION").build();

        assertThatThrownBy(() -> handbookService.createDoctorHandbook(validReq, null))
                .isInstanceOf(AccessDeniedException.class);
        when(userRepository.findByUsername("24520579")).thenReturn(Optional.of(studentUser));
        assertThatThrownBy(() -> handbookService.createDoctorHandbook(validReq, "24520579"))
                .isInstanceOf(AccessDeniedException.class);

        when(userRepository.findByUsername("bs02")).thenReturn(Optional.of(otherDoctorUser));
        when(handbookRepository.findByIdWithPublisher(9L)).thenReturn(Optional.of(pendingHandbook));
        assertThatThrownBy(() -> handbookService.getDoctorHandbookById(9L, "bs02"))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> handbookService.updateDoctorHandbook(9L, validReq, "bs02"))
                .isInstanceOf(AccessDeniedException.class);

        when(userRepository.findByUsername("bs01")).thenReturn(Optional.of(doctorUser));
        when(handbookRepository.findByIdWithPublisher(11L)).thenReturn(Optional.of(hiddenHandbook));
        assertThatThrownBy(() -> handbookService.updateDoctorHandbook(11L, validReq, "bs01"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("PUBLISHED");
    }

    @Test
    @DisplayName("Admin - Duyệt (PENDING -> PUBLISHED) và Từ chối (PENDING -> REJECTED) kèm gửi thông báo In-App cho Bác sĩ")
    void adminApproveAndRejectHandbook_SuccessAndNotifications() {
        User longAdmin = new User("ctsv_manager_2026", "pwd", "Quản lý CTSV", Role.BAN_QUAN_LY, UserStatus.ACTIVE);
        longAdmin.setId(9L);
        when(userRepository.findByUsername("ctsv_manager_2026")).thenReturn(Optional.of(longAdmin));
        when(managementStaffRepository.findById(9L)).thenReturn(Optional.empty());
        when(handbookRepository.findByIdWithPublisher(9L)).thenReturn(Optional.of(pendingHandbook));

        HandbookResponse approved = handbookService.approveHandbook(9L, "ctsv_manager_2026");
        assertThat(approved.getStatus()).isEqualTo("PUBLISHED");
        assertThat(approved.getPublisherId()).isEqualTo(9L);
        assertThat(approved.getPublishedAt()).isNotNull();
        assertThat(approved.getRejectReason()).isNull();

        ArgumentCaptor<Notification> notifCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(notifCaptor.capture());
        assertThat(notifCaptor.getValue().getTopic()).isEqualTo("HANDBOOK_APPROVED");
        verify(notificationRecipientRepository).save(any(NotificationRecipient.class));

        // Tạo bài PENDING khác để test Từ chối
        Handbook anotherPending = Handbook.builder()
                .id(15L)
                .title("A".repeat(195))
                .content("Nội dung...")
                .topic("RELAXATION")
                .status("PENDING")
                .author(doctorUser)
                .build();
        when(userRepository.findByUsername("admin01")).thenReturn(Optional.of(adminUser));
        when(managementStaffRepository.findById(1L)).thenReturn(Optional.of(managementStaff));
        when(handbookRepository.findByIdWithPublisher(15L)).thenReturn(Optional.of(anotherPending));

        HandbookResponse rejected = handbookService.rejectHandbook(15L, "  Nội dung còn sơ sài  ", "admin01");
        assertThat(rejected.getStatus()).isEqualTo("REJECTED");
        assertThat(rejected.getRejectReason()).isEqualTo("Nội dung còn sơ sài");
        assertThat(rejected.getPublisherId()).isEqualTo(1L);

        // Chặn duyệt/từ chối bài không ở trạng thái PENDING hoặc thiếu lý do
        assertThatThrownBy(() -> handbookService.approveHandbook(15L, "admin01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> handbookService.rejectHandbook(15L, "Lý do hợp lệ", "admin01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> handbookService.rejectHandbook(15L, "   ", "admin01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> handbookService.rejectHandbook(15L, "R".repeat(1001), "admin01"))
                .isInstanceOf(BadRequestException.class);

        // Nếu lưu notification lỗi vẫn không làm fail giao dịch duyệt bài
        Handbook pendingNotifFail = Handbook.builder()
                .id(16L).title("Test lỗi thông báo").content("Nội dung").topic("RELAXATION")
                .status("PENDING").author(doctorUser).build();
        when(handbookRepository.findByIdWithPublisher(16L)).thenReturn(Optional.of(pendingNotifFail));
        when(notificationRepository.save(any(Notification.class))).thenThrow(new RuntimeException("DB notify error"));
        assertThat(handbookService.approveHandbook(16L, "admin01").getStatus()).isEqualTo("PUBLISHED");
    }

    @Test
    @DisplayName("Admin - Lọc danh sách, chuyển PUBLISHED <-> HIDDEN, chặn toggle PENDING/REJECTED, xóa và validation biên")
    void adminListToggleDeleteAndEdgeCases() {
        when(handbookRepository.searchHandbooks("", "", "")).thenReturn(List.of(pendingHandbook, publishedHandbook));
        assertThat(handbookService.getAllHandbooksForAdmin(null, null, null)).hasSize(2);
        assertThatThrownBy(() -> handbookService.getAllHandbooksForAdmin(null, null, "INVALID_STATUS"))
                .isInstanceOf(BadRequestException.class);

        when(handbookRepository.findByIdWithPublisher(11L)).thenReturn(Optional.of(hiddenHandbook));
        assertThat(handbookService.getHandbookByIdForAdmin(11L).getStatus()).isEqualTo("HIDDEN");
        assertThat(handbookService.updateHandbookStatus(11L, "published").getStatus()).isEqualTo("PUBLISHED");
        assertThat(handbookService.updateHandbookStatus(11L, "hidden").getStatus()).isEqualTo("HIDDEN");

        when(handbookRepository.findByIdWithPublisher(9L)).thenReturn(Optional.of(pendingHandbook));
        assertThatThrownBy(() -> handbookService.updateHandbookStatus(9L, "PUBLISHED"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Duyệt");

        assertThatThrownBy(() -> handbookService.updateHandbookStatus(11L, "PENDING"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> handbookService.updateHandbookStatus(11L, "  "))
                .isInstanceOf(BadRequestException.class);

        when(handbookRepository.findById(11L)).thenReturn(Optional.of(hiddenHandbook));
        handbookService.deleteHandbook(11L);
        verify(handbookRepository).delete(eq(hiddenHandbook));

        // Constructor 3 tham số & lỗi validation đầu vào
        HandbookServiceImpl basicService = new HandbookServiceImpl(
                handbookRepository, managementStaffRepository, userRepository);
        when(userRepository.findByUsername("admin01")).thenReturn(Optional.of(adminUser));
        when(managementStaffRepository.findById(1L)).thenReturn(Optional.of(managementStaff));
        Handbook pendingNoNotify = Handbook.builder()
                .id(17L).title("Bài không có author").content("ND").topic("RELAXATION").status("PENDING").build();
        when(handbookRepository.findByIdWithPublisher(17L)).thenReturn(Optional.of(pendingNoNotify));
        assertThat(basicService.approveHandbook(17L, "admin01").getStatus()).isEqualTo("PUBLISHED");

        assertThatThrownBy(() -> handbookService.createDoctorHandbook(null, "bs01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> handbookService.createDoctorHandbook(
                HandbookRequest.builder().title("   ").content("ND").topic("RELAXATION").build(), "bs01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> handbookService.createDoctorHandbook(
                HandbookRequest.builder().title("A".repeat(201)).content("ND").topic("RELAXATION").build(), "bs01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> handbookService.createDoctorHandbook(
                HandbookRequest.builder().title("TD").content("   ").topic("RELAXATION").build(), "bs01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> handbookService.createDoctorHandbook(
                HandbookRequest.builder().title("TD").content("ND").topic("   ").build(), "bs01"))
                .isInstanceOf(BadRequestException.class);

        when(userRepository.findByUsername("bs01")).thenReturn(Optional.of(doctorUser));
        assertThatThrownBy(() -> handbookService.createDoctorHandbook(
                HandbookRequest.builder().title("TD").content("ND").topic("FIRST_AID").build(), "bs01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> handbookService.createDoctorHandbook(
                HandbookRequest.builder().title("TD").content("ND").topic("UNKNOWN").build(), "bs01"))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> handbookService.getPublishedHandbookById(null)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> handbookService.deleteHandbook(null)).isInstanceOf(BadRequestException.class);
        when(handbookRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> handbookService.deleteHandbook(999L)).isInstanceOf(ResourceNotFoundException.class);

        assertThatThrownBy(() -> handbookService.approveHandbook(9L, "  ")).isInstanceOf(AccessDeniedException.class);
        when(userRepository.findByUsername("24520579")).thenReturn(Optional.of(studentUser));
        assertThatThrownBy(() -> handbookService.approveHandbook(9L, "24520579")).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Tích hợp NotificationDispatchService: Báo Admin khi nộp/gửi duyệt lại và gom duyệt/từ chối qua engine chung")
    void unifiedNotificationDispatchService_SubmissionAndReview() {
        NotificationDispatchService dispatchService = mock(NotificationDispatchService.class);
        HandbookServiceImpl unifiedService = new HandbookServiceImpl(
                handbookRepository, managementStaffRepository, userRepository, dispatchService);

        when(userRepository.findByUsername("bs01")).thenReturn(Optional.of(doctorUser));
        when(userRepository.findByUsername("admin01")).thenReturn(Optional.of(adminUser));
        when(managementStaffRepository.findById(1L)).thenReturn(Optional.of(managementStaff));
        when(handbookRepository.save(any(Handbook.class))).thenAnswer(inv -> {
            Handbook h = inv.getArgument(0);
            if (h.getId() == null) {
                h.setId(99L);
            }
            return h;
        });

        // 1. Tạo bài mới -> gọi notifyHandbookSubmitted(..., false)
        HandbookRequest newReq = HandbookRequest.builder()
                .title("Bài mới chờ duyệt")
                .content("Nội dung chi tiết")
                .topic("RELAXATION")
                .build();
        HandbookResponse created = unifiedService.createDoctorHandbook(newReq, "bs01");
        assertThat(created.getStatus()).isEqualTo("PENDING");
        verify(dispatchService, times(1)).notifyHandbookSubmitted(any(Handbook.class), eq(doctorUser), eq(false));

        // 2. Sửa bài đang PENDING -> không spam lại thông báo nộp bài
        when(handbookRepository.findByIdWithPublisher(9L)).thenReturn(Optional.of(pendingHandbook));
        unifiedService.updateDoctorHandbook(9L, newReq, "bs01");
        verify(dispatchService, times(1)).notifyHandbookSubmitted(any(Handbook.class), eq(doctorUser), eq(false));
        verify(dispatchService, never()).notifyHandbookSubmitted(any(Handbook.class), eq(doctorUser), eq(true));

        // 3. Sửa gửi duyệt lại từ REJECTED -> gọi notifyHandbookSubmitted(..., true)
        when(handbookRepository.findByIdWithPublisher(12L)).thenReturn(Optional.of(rejectedHandbook));
        unifiedService.updateDoctorHandbook(12L, newReq, "bs01");
        verify(dispatchService, times(1)).notifyHandbookSubmitted(eq(rejectedHandbook), eq(doctorUser), eq(true));

        // 3b. Sửa bài đã PUBLISHED -> chuyển về PENDING và gọi notifyHandbookSubmitted(..., true) báo Phòng CTSV duyệt lại
        when(handbookRepository.findByIdWithPublisher(10L)).thenReturn(Optional.of(publishedHandbook));
        HandbookResponse updatedPublished = unifiedService.updateDoctorHandbook(10L, newReq, "bs01");
        assertThat(updatedPublished.getStatus()).isEqualTo("PENDING");
        verify(dispatchService, times(1)).notifyHandbookSubmitted(eq(publishedHandbook), eq(doctorUser), eq(true));

        // 4. Duyệt và từ chối -> gọi notifyHandbookReviewed qua engine chung
        Handbook pendingApprove = Handbook.builder()
                .id(20L).title("Chờ duyệt 20").content("ND").topic("RELAXATION")
                .status("PENDING").author(doctorUser).build();
        when(handbookRepository.findByIdWithPublisher(20L)).thenReturn(Optional.of(pendingApprove));
        unifiedService.approveHandbook(20L, "admin01");
        verify(dispatchService).notifyHandbookReviewed(eq(pendingApprove), eq(doctorUser), eq(true), eq(null));

        Handbook pendingReject = Handbook.builder()
                .id(21L).title("Chờ duyệt 21").content("ND").topic("RELAXATION")
                .status("PENDING").author(doctorUser).build();
        when(handbookRepository.findByIdWithPublisher(21L)).thenReturn(Optional.of(pendingReject));
        unifiedService.rejectHandbook(21L, "Thiếu dẫn chứng", "admin01");
        verify(dispatchService).notifyHandbookReviewed(eq(pendingReject), eq(doctorUser), eq(false), eq("Thiếu dẫn chứng"));

        // 5. Nếu NotificationDispatchService ném lỗi vẫn không fail create/approve
        doThrow(new RuntimeException("Notify error"))
                .when(dispatchService).notifyHandbookSubmitted(any(), any(), eq(false));
        doThrow(new RuntimeException("Review notify error"))
                .when(dispatchService).notifyHandbookReviewed(any(), any(), eq(true), eq(null));
        assertThat(unifiedService.createDoctorHandbook(newReq, "bs01").getStatus()).isEqualTo("PENDING");
        Handbook pendingErr = Handbook.builder()
                .id(22L).title("Chờ duyệt 22").content("ND").topic("RELAXATION")
                .status("PENDING").author(doctorUser).build();
        when(handbookRepository.findByIdWithPublisher(22L)).thenReturn(Optional.of(pendingErr));
        assertThat(unifiedService.approveHandbook(22L, "admin01").getStatus()).isEqualTo("PUBLISHED");
    }
}
