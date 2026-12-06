/**
 * Triển khai nghiệp vụ Chuông thông báo cá nhân cho người dùng đăng nhập (UC-02.A).
 */
package com.unicare.application.service.impl;

import com.unicare.application.dto.response.NotificationItemResponse;
import com.unicare.application.dto.response.NotificationListResponse;
import com.unicare.application.service.NotificationService;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.Notification;
import com.unicare.domain.entity.NotificationRecipient;
import com.unicare.domain.entity.User;
import com.unicare.domain.repository.NotificationRecipientRepository;
import com.unicare.domain.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

@Service
public class NotificationServiceImpl implements NotificationService {

    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final String STATUS_SENT = "SENT";

    private final NotificationRecipientRepository notificationRecipientRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    @Autowired
    public NotificationServiceImpl(
            NotificationRecipientRepository notificationRecipientRepository,
            UserRepository userRepository
    ) {
        this(notificationRecipientRepository, userRepository, Clock.system(VIETNAM_ZONE));
    }

    public NotificationServiceImpl(
            NotificationRecipientRepository notificationRecipientRepository,
            UserRepository userRepository,
            Clock clock
    ) {
        this.notificationRecipientRepository = notificationRecipientRepository;
        this.userRepository = userRepository;
        this.clock = clock != null ? clock : Clock.system(VIETNAM_ZONE);
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationListResponse getMyNotifications(String currentUsername, boolean unreadOnly, String type) {
        User currentUser = resolveAuthenticatedUser(currentUsername);
        String normalizedType = normalizeTypeFilter(type);

        List<NotificationRecipient> recipients = notificationRecipientRepository.findSentNotificationsForUser(
                currentUser.getId(),
                unreadOnly,
                normalizedType
        );
        long unreadCount = notificationRecipientRepository.countUnreadSentByUserId(currentUser.getId());

        List<NotificationItemResponse> items = (recipients == null || recipients.isEmpty())
                ? Collections.emptyList()
                : recipients.stream()
                        .map(NotificationItemResponse::fromEntity)
                        .toList();

        return new NotificationListResponse(unreadCount, items);
    }

    @Override
    @Transactional
    public NotificationItemResponse markAsRead(Long recipientId, String currentUsername) {
        User currentUser = resolveAuthenticatedUser(currentUsername);

        NotificationRecipient recipient = notificationRecipientRepository.findByIdWithDetails(recipientId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy thông báo với mã ID: " + recipientId));

        Notification notification = recipient.getNotification();
        if (notification == null || !STATUS_SENT.equalsIgnoreCase(notification.getStatus())) {
            throw new ResourceNotFoundException("Không tìm thấy thông báo với mã ID: " + recipientId);
        }

        if (recipient.getUser() == null || !recipient.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("Bạn không có quyền đánh dấu đã đọc thông báo của người dùng khác");
        }

        if (!Boolean.TRUE.equals(recipient.getIsRead())) {
            recipient.setIsRead(true);
            recipient.setReadAt(OffsetDateTime.now(clock));
            notificationRecipientRepository.save(recipient);
        }

        return NotificationItemResponse.fromEntity(recipient);
    }

    @Override
    @Transactional
    public int markAllAsRead(String currentUsername) {
        User currentUser = resolveAuthenticatedUser(currentUsername);
        List<NotificationRecipient> unreadRecipients = notificationRecipientRepository
                .findUnreadSentByUserId(currentUser.getId());

        if (unreadRecipients == null || unreadRecipients.isEmpty()) {
            return 0;
        }

        OffsetDateTime now = OffsetDateTime.now(clock);
        for (NotificationRecipient recipient : unreadRecipients) {
            recipient.setIsRead(true);
            recipient.setReadAt(now);
        }
        notificationRecipientRepository.saveAll(unreadRecipients);
        return unreadRecipients.size();
    }

    private User resolveAuthenticatedUser(String currentUsername) {
        if (currentUsername == null || currentUsername.isBlank()) {
            throw new AccessDeniedException("Yêu cầu đăng nhập để thực hiện thao tác này");
        }
        return userRepository.findByUsername(currentUsername.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản: " + currentUsername));
    }

    private String normalizeTypeFilter(String rawType) {
        if (rawType == null || rawType.isBlank() || "ALL".equalsIgnoreCase(rawType.trim())) {
            return "";
        }
        return rawType.trim().toUpperCase(Locale.ROOT);
    }
}
