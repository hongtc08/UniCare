package com.unicare.application.service;

import com.unicare.application.dto.response.NotificationItemResponse;
import com.unicare.application.dto.response.NotificationListResponse;
import com.unicare.application.service.impl.NotificationServiceImpl;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.Notification;
import com.unicare.domain.entity.NotificationRecipient;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.UserStatus;
import com.unicare.domain.repository.NotificationRecipientRepository;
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
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    private NotificationRecipientRepository notificationRecipientRepository;

    @Mock
    private UserRepository userRepository;

    private Clock fixedClock;
    private NotificationServiceImpl notificationService;

    private User studentUser;
    private User otherUser;
    private Notification sentNotification;
    private Notification draftNotification;
    private NotificationRecipient unreadRecipient;
    private NotificationRecipient alreadyReadRecipient;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(Instant.parse("2026-12-06T09:00:00Z"), NotificationServiceImpl.VIETNAM_ZONE);
        notificationService = new NotificationServiceImpl(notificationRecipientRepository, userRepository, fixedClock);

        studentUser = new User("24520001", "hash", "Nguyễn Văn Sinh", Role.SINH_VIEN, UserStatus.ACTIVE);
        studentUser.setId(10L);

        otherUser = new User("24520002", "hash", "Trần Thị Khác", Role.SINH_VIEN, UserStatus.ACTIVE);
        otherUser.setId(20L);

        sentNotification = Notification.builder()
                .id(100L)
                .type("BROADCAST")
                .topic("Tâm lý mùa thi")
                .title("Hội thảo Chăm sóc Sức khỏe Tinh thần")
                .content("Mời các bạn sinh viên tham dự buổi chia sẻ kỹ năng giảm căng thẳng mùa thi.")
                .targetScope("ALL")
                .status("SENT")
                .createdAt(OffsetDateTime.now(fixedClock).minusHours(2))
                .build();

        draftNotification = Notification.builder()
                .id(101L)
                .type("BROADCAST")
                .title("Bản nháp")
                .content("Nội dung nháp")
                .targetScope("ALL")
                .status("DRAFT")
                .createdAt(OffsetDateTime.now(fixedClock))
                .build();

        unreadRecipient = NotificationRecipient.builder()
                .id(501L)
                .notification(sentNotification)
                .user(studentUser)
                .isRead(false)
                .readAt(null)
                .isPushed(false)
                .build();

        alreadyReadRecipient = NotificationRecipient.builder()
                .id(502L)
                .notification(sentNotification)
                .user(studentUser)
                .isRead(true)
                .readAt(OffsetDateTime.now(fixedClock).minusMinutes(30))
                .isPushed(true)
                .build();
    }

    @Test
    @DisplayName("getMyNotifications: Lấy danh sách thông báo SENT, đếm chính xác unreadCount và hỗ trợ lọc type/unreadOnly")
    void getMyNotifications_SuccessAndFilters() {
        NotificationServiceImpl autowiredCtor = new NotificationServiceImpl(notificationRecipientRepository, userRepository);
        NotificationServiceImpl nullClockCtor = new NotificationServiceImpl(notificationRecipientRepository, userRepository, null);
        assertThat(autowiredCtor).isNotNull();
        assertThat(nullClockCtor).isNotNull();

        when(userRepository.findByUsername("24520001")).thenReturn(Optional.of(studentUser));
        when(notificationRecipientRepository.findSentNotificationsForUser(10L, false, ""))
                .thenReturn(List.of(unreadRecipient, alreadyReadRecipient));
        when(notificationRecipientRepository.countUnreadSentByUserId(10L)).thenReturn(1L);

        NotificationListResponse allResp = notificationService.getMyNotifications(" 24520001 ", false, null);
        assertThat(allResp.getUnreadCount()).isEqualTo(1L);
        assertThat(allResp.getItems()).hasSize(2);
        assertThat(allResp.getItems().get(0).getId()).isEqualTo(501L);
        assertThat(allResp.getItems().get(0).getNotificationId()).isEqualTo(100L);
        assertThat(allResp.getItems().get(0).getTitle()).isEqualTo("Hội thảo Chăm sóc Sức khỏe Tinh thần");
        assertThat(allResp.getItems().get(0).getIsRead()).isFalse();

        // Lọc theo type = "broadcast" & unreadOnly = true
        when(notificationRecipientRepository.findSentNotificationsForUser(10L, true, "BROADCAST"))
                .thenReturn(List.of(unreadRecipient));
        NotificationListResponse filteredResp = notificationService.getMyNotifications("24520001", true, " broadcast ");
        assertThat(filteredResp.getItems()).hasSize(1);
        assertThat(filteredResp.getUnreadCount()).isEqualTo(1L);

        // Lọc với type = "ALL" hoặc chuỗi rỗng và danh sách trả về null/rỗng
        when(notificationRecipientRepository.findSentNotificationsForUser(10L, false, ""))
                .thenReturn(null);
        NotificationListResponse emptyFromNull = notificationService.getMyNotifications("24520001", false, "ALL");
        assertThat(emptyFromNull.getItems()).isEmpty();

        when(notificationRecipientRepository.findSentNotificationsForUser(10L, true, ""))
                .thenReturn(Collections.emptyList());
        NotificationListResponse emptyFromList = notificationService.getMyNotifications("24520001", true, "   ");
        assertThat(emptyFromList.getItems()).isEmpty();
    }

    @Test
    @DisplayName("markAsRead: Đánh dấu thông báo chưa đọc thành đã đọc và giữ nguyên nếu đã đọc trước đó")
    void markAsRead_SuccessAndIdempotent() {
        when(userRepository.findByUsername("24520001")).thenReturn(Optional.of(studentUser));
        when(notificationRecipientRepository.findByIdWithDetails(501L)).thenReturn(Optional.of(unreadRecipient));
        when(notificationRecipientRepository.findByIdWithDetails(502L)).thenReturn(Optional.of(alreadyReadRecipient));

        NotificationItemResponse marked = notificationService.markAsRead(501L, "24520001");
        assertThat(marked.getId()).isEqualTo(501L);
        assertThat(marked.getIsRead()).isTrue();
        assertThat(marked.getReadAt()).isEqualTo(OffsetDateTime.now(fixedClock));
        verify(notificationRecipientRepository).save(unreadRecipient);

        // Gọi lại trên bản ghi đã đọc -> không ghi đè readAt hay gọi save thừa
        OffsetDateTime originalReadAt = alreadyReadRecipient.getReadAt();
        NotificationItemResponse idempotent = notificationService.markAsRead(502L, "24520001");
        assertThat(idempotent.getIsRead()).isTrue();
        assertThat(idempotent.getReadAt()).isEqualTo(originalReadAt);
        verify(notificationRecipientRepository, never()).save(alreadyReadRecipient);
    }

    @Test
    @DisplayName("markAsRead: Chặn IDOR khi đọc thông báo người khác (403) và báo 404 khi không tồn tại hoặc thông báo DRAFT")
    void markAsRead_SecurityAndNotFound() {
        when(userRepository.findByUsername("24520002")).thenReturn(Optional.of(otherUser));
        when(notificationRecipientRepository.findByIdWithDetails(501L)).thenReturn(Optional.of(unreadRecipient));

        assertThatThrownBy(() -> notificationService.markAsRead(501L, "24520002"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("không có quyền đánh dấu đã đọc thông báo của người dùng khác");

        NotificationRecipient nullUserRecipient = NotificationRecipient.builder()
                .id(503L).notification(sentNotification).user(null).isRead(false).build();
        when(notificationRecipientRepository.findByIdWithDetails(503L)).thenReturn(Optional.of(nullUserRecipient));
        assertThatThrownBy(() -> notificationService.markAsRead(503L, "24520002"))
                .isInstanceOf(AccessDeniedException.class);

        when(notificationRecipientRepository.findByIdWithDetails(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> notificationService.markAsRead(999L, "24520002"))
                .isInstanceOf(ResourceNotFoundException.class);

        NotificationRecipient draftRec = NotificationRecipient.builder()
                .id(504L).notification(draftNotification).user(otherUser).isRead(false).build();
        when(notificationRecipientRepository.findByIdWithDetails(504L)).thenReturn(Optional.of(draftRec));
        assertThatThrownBy(() -> notificationService.markAsRead(504L, "24520002"))
                .isInstanceOf(ResourceNotFoundException.class);

        NotificationRecipient nullNotifRec = NotificationRecipient.builder()
                .id(505L).notification(null).user(otherUser).isRead(false).build();
        when(notificationRecipientRepository.findByIdWithDetails(505L)).thenReturn(Optional.of(nullNotifRec));
        assertThatThrownBy(() -> notificationService.markAsRead(505L, "24520002"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("markAllAsRead & xác thực người dùng: Cập nhật hàng loạt thông báo chưa đọc và kiểm tra lỗi đăng nhập")
    void markAllAsRead_And_AuthValidation() {
        assertThatThrownBy(() -> notificationService.getMyNotifications(null, false, null))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> notificationService.getMyNotifications("   ", false, null))
                .isInstanceOf(AccessDeniedException.class);

        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> notificationService.markAllAsRead("ghost"))
                .isInstanceOf(ResourceNotFoundException.class);

        when(userRepository.findByUsername("24520001")).thenReturn(Optional.of(studentUser));
        when(notificationRecipientRepository.findUnreadSentByUserId(10L)).thenReturn(List.of(unreadRecipient));

        int updated = notificationService.markAllAsRead("24520001");
        assertThat(updated).isEqualTo(1);
        assertThat(unreadRecipient.getIsRead()).isTrue();
        assertThat(unreadRecipient.getReadAt()).isEqualTo(OffsetDateTime.now(fixedClock));
        verify(notificationRecipientRepository).saveAll(anyList());

        // Khi không còn thông báo chưa đọc (null hoặc rỗng) -> trả 0 và không gọi saveAll thêm
        reset(notificationRecipientRepository);
        when(notificationRecipientRepository.findUnreadSentByUserId(10L)).thenReturn(Collections.emptyList());
        assertThat(notificationService.markAllAsRead("24520001")).isZero();

        when(notificationRecipientRepository.findUnreadSentByUserId(10L)).thenReturn(null);
        assertThat(notificationService.markAllAsRead("24520001")).isZero();
        verify(notificationRecipientRepository, never()).saveAll(anyList());

        // Kiểm tra DTO helpers
        assertThat(NotificationItemResponse.fromEntity(null)).isNull();
        NotificationRecipient noNotif = NotificationRecipient.builder().id(1L).notification(null).isRead(false).build();
        NotificationItemResponse mappedNoNotif = NotificationItemResponse.fromEntity(noNotif);
        assertThat(mappedNoNotif.getNotificationId()).isNull();

        NotificationItemResponse dto = new NotificationItemResponse();
        dto.setId(9L);
        dto.setNotificationId(99L);
        dto.setType("APPOINTMENT_REMINDER");
        dto.setTopic("Nhắc lịch");
        dto.setTitle("Nhắc lịch hẹn");
        dto.setContent("Còn 2 giờ");
        dto.setIsRead(true);
        dto.setReadAt(OffsetDateTime.now(fixedClock));
        dto.setCreatedAt(OffsetDateTime.now(fixedClock));
        assertThat(dto.getType()).isEqualTo("APPOINTMENT_REMINDER");
        assertThat(dto.getTopic()).isEqualTo("Nhắc lịch");
        assertThat(dto.getContent()).isEqualTo("Còn 2 giờ");
        assertThat(dto.getCreatedAt()).isNotNull();

        NotificationListResponse listDto = new NotificationListResponse();
        listDto.setUnreadCount(3L);
        listDto.setItems(null);
        assertThat(listDto.getUnreadCount()).isEqualTo(3L);
        assertThat(listDto.getItems()).isEmpty();
    }
}
