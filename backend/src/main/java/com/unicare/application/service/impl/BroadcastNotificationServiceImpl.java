package com.unicare.application.service.impl;

import com.unicare.application.dto.request.BroadcastNotificationRequest;
import com.unicare.application.dto.response.BroadcastNotificationResponse;
import com.unicare.application.service.BroadcastNotificationService;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.Faculty;
import com.unicare.domain.entity.Notification;
import com.unicare.domain.entity.NotificationRecipient;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.UserStatus;
import com.unicare.domain.repository.FacultyRepository;
import com.unicare.domain.repository.NotificationRecipientRepository;
import com.unicare.domain.repository.NotificationRepository;
import com.unicare.domain.repository.UserRepository;
import com.unicare.infrastructure.notification.EmailNotificationSender;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Triển khai nghiệp vụ phát thông báo diện rộng cho Sinh viên toàn trường hoặc theo Khoa (UC-12.A).
 */
@Service
public class BroadcastNotificationServiceImpl implements BroadcastNotificationService {

    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final String TYPE_BROADCAST = "BROADCAST";
    public static final String SCOPE_ALL = "ALL";
    public static final String SCOPE_FACULTY = "FACULTY";
    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_SENT = "SENT";

    private final NotificationRepository notificationRepository;
    private final NotificationRecipientRepository notificationRecipientRepository;
    private final UserRepository userRepository;
    private final FacultyRepository facultyRepository;
    private final Clock clock;
    private EmailNotificationSender emailNotificationSender;

    @Autowired
    public BroadcastNotificationServiceImpl(
            NotificationRepository notificationRepository,
            NotificationRecipientRepository notificationRecipientRepository,
            UserRepository userRepository,
            FacultyRepository facultyRepository
    ) {
        this(
                notificationRepository,
                notificationRecipientRepository,
                userRepository,
                facultyRepository,
                Clock.system(VIETNAM_ZONE),
                null
        );
    }

    public BroadcastNotificationServiceImpl(
            NotificationRepository notificationRepository,
            NotificationRecipientRepository notificationRecipientRepository,
            UserRepository userRepository,
            FacultyRepository facultyRepository,
            Clock clock
    ) {
        this(
                notificationRepository,
                notificationRecipientRepository,
                userRepository,
                facultyRepository,
                clock,
                null
        );
    }

    public BroadcastNotificationServiceImpl(
            NotificationRepository notificationRepository,
            NotificationRecipientRepository notificationRecipientRepository,
            UserRepository userRepository,
            FacultyRepository facultyRepository,
            Clock clock,
            EmailNotificationSender emailNotificationSender
    ) {
        this.notificationRepository = notificationRepository;
        this.notificationRecipientRepository = notificationRecipientRepository;
        this.userRepository = userRepository;
        this.facultyRepository = facultyRepository;
        this.clock = clock != null ? clock : Clock.system(VIETNAM_ZONE);
        this.emailNotificationSender = emailNotificationSender;
    }

    @Autowired(required = false)
    public void setEmailNotificationSender(EmailNotificationSender emailNotificationSender) {
        this.emailNotificationSender = emailNotificationSender;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BroadcastNotificationResponse> getAllBroadcasts(String currentUsername) {
        authorizeManager(currentUsername);
        List<Notification> list = notificationRepository.findBroadcastNotificationsOrderByCreatedAtDesc();
        if (list == null || list.isEmpty()) {
            return List.of();
        }

        List<Long> sentIds = list.stream()
                .filter(n -> n.getId() != null && STATUS_SENT.equalsIgnoreCase(n.getStatus()))
                .map(Notification::getId)
                .toList();

        Map<Long, Long> recipientCountMap = new LinkedHashMap<>();
        if (!sentIds.isEmpty()) {
            List<Object[]> rows = notificationRecipientRepository.countRecipientsByNotificationIds(sentIds);
            if (rows != null) {
                for (Object[] row : rows) {
                    if (row != null && row.length >= 2 && row[0] instanceof Number idNum && row[1] instanceof Number cntNum) {
                        recipientCountMap.put(idNum.longValue(), cntNum.longValue());
                    }
                }
            }
        }

        return list.stream()
                .map(n -> {
                    long count = (n.getId() != null && STATUS_SENT.equalsIgnoreCase(n.getStatus()))
                            ? recipientCountMap.getOrDefault(n.getId(), 0L)
                            : 0L;
                    return BroadcastNotificationResponse.fromEntity(n, count);
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BroadcastNotificationResponse getBroadcastById(Long id, String currentUsername) {
        authorizeManager(currentUsername);
        Notification notification = notificationRepository.findByIdWithAuthor(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông báo diện rộng với ID: " + id));
        validateBroadcastScope(notification.getTargetScope());
        long count = STATUS_SENT.equalsIgnoreCase(notification.getStatus())
                ? notificationRecipientRepository.countByNotificationId(notification.getId())
                : 0L;
        return BroadcastNotificationResponse.fromEntity(notification, count);
    }

    @Override
    @Transactional
    public BroadcastNotificationResponse createBroadcast(BroadcastNotificationRequest request, String currentUsername) {
        User author = authorizeManager(currentUsername);
        ValidatedBroadcast payload = validateAndNormalizeRequest(request);

        Notification notification = Notification.builder()
                .type(TYPE_BROADCAST)
                .topic(payload.topic())
                .title(payload.title())
                .content(payload.content())
                .targetScope(payload.targetScope())
                .scopeValue(payload.scopeValue())
                .status(payload.status())
                .author(author)
                .createdAt(OffsetDateTime.now(clock))
                .build();

        Notification saved = notificationRepository.save(notification);
        long recipientCount = dispatchIfSent(saved, payload.targetScope(), payload.facultyIds());
        return BroadcastNotificationResponse.fromEntity(saved, recipientCount);
    }

    @Override
    @Transactional
    public BroadcastNotificationResponse updateBroadcast(Long id, BroadcastNotificationRequest request, String currentUsername) {
        User author = authorizeManager(currentUsername);
        Notification existing = notificationRepository.findByIdWithAuthor(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông báo diện rộng với ID: " + id));

        validateBroadcastScope(existing.getTargetScope());
        if (STATUS_SENT.equalsIgnoreCase(existing.getStatus())) {
            throw new BadRequestException("Thông báo đã phát hành (SENT) không thể chỉnh sửa");
        }

        ValidatedBroadcast payload = validateAndNormalizeRequest(request);

        existing.setTopic(payload.topic());
        existing.setTitle(payload.title());
        existing.setContent(payload.content());
        existing.setTargetScope(payload.targetScope());
        existing.setScopeValue(payload.scopeValue());
        existing.setStatus(payload.status());
        if (existing.getAuthor() == null) {
            existing.setAuthor(author);
        }

        Notification saved = notificationRepository.save(existing);
        long recipientCount = dispatchIfSent(saved, payload.targetScope(), payload.facultyIds());
        return BroadcastNotificationResponse.fromEntity(saved, recipientCount);
    }

    private long dispatchIfSent(Notification saved, String targetScope, List<Integer> facultyIds) {
        if (!STATUS_SENT.equalsIgnoreCase(saved.getStatus())) {
            return 0L;
        }

        List<User> targetUsers = SCOPE_ALL.equals(targetScope)
                ? userRepository.findByRoleAndStatus(Role.SINH_VIEN, UserStatus.ACTIVE)
                : userRepository.findStudentsByRoleAndStatusAndFacultyIds(Role.SINH_VIEN, UserStatus.ACTIVE, facultyIds);

        if (targetUsers == null || targetUsers.isEmpty()) {
            return 0L;
        }

        // Khử trùng lặp theo userId trước khi batch-insert
        Map<Long, User> uniqueUsers = new LinkedHashMap<>();
        for (User user : targetUsers) {
            if (user != null && user.getId() != null) {
                uniqueUsers.putIfAbsent(user.getId(), user);
            }
        }

        List<NotificationRecipient> recipients = new ArrayList<>(uniqueUsers.size());
        for (User user : uniqueUsers.values()) {
            recipients.add(NotificationRecipient.builder()
                    .notification(saved)
                    .user(user)
                    .isRead(false)
                    .isPushed(false)
                    .build());
        }

        List<NotificationRecipient> savedRecipients = notificationRecipientRepository.saveAll(recipients);
        if (emailNotificationSender != null) {
            List<NotificationRecipient> toSend = (savedRecipients != null && !savedRecipients.isEmpty())
                    ? savedRecipients
                    : recipients;
            emailNotificationSender.sendNotificationEmailsAsync(saved, toSend);
        }
        return recipients.size();
    }

    private User authorizeManager(String currentUsername) {
        if (currentUsername == null || currentUsername.isBlank()) {
            throw new AccessDeniedException("Yêu cầu đăng nhập để thực hiện thao tác này");
        }
        User user = userRepository.findByUsername(currentUsername.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản: " + currentUsername));
        if (user.getRole() != Role.BAN_QUAN_LY) {
            throw new AccessDeniedException("Chỉ Phòng CTSV / Ban quản lý mới có quyền quản lý thông báo diện rộng");
        }
        return user;
    }

    private ValidatedBroadcast validateAndNormalizeRequest(BroadcastNotificationRequest request) {
        if (request == null) {
            throw new BadRequestException("Dữ liệu thông báo diện rộng không được để trống");
        }

        String title = trimToNull(request.getTitle());
        if (title == null) {
            throw new BadRequestException("Tiêu đề thông báo không được để trống");
        }
        if (title.length() > 200) {
            throw new BadRequestException("Tiêu đề thông báo không được vượt quá 200 ký tự");
        }

        String content = trimToNull(request.getContent());
        if (content == null) {
            throw new BadRequestException("Nội dung thông báo không được để trống");
        }

        String topic = trimToNull(request.getTopic());
        if (topic != null && topic.length() > 50) {
            throw new BadRequestException("Chủ đề thông báo không được vượt quá 50 ký tự");
        }

        String scope = validateBroadcastScope(request.getTargetScope());

        List<Integer> validatedFacultyIds = List.of();
        String scopeValue = null;
        if (SCOPE_FACULTY.equals(scope)) {
            List<Integer> rawIds = request.getFacultyIds();
            if (rawIds == null || rawIds.isEmpty()) {
                throw new BadRequestException("Vui lòng chọn ít nhất một Khoa khi gửi thông báo theo phạm vi FACULTY");
            }
            Set<Integer> uniqueIds = new LinkedHashSet<>();
            for (Integer id : rawIds) {
                if (id == null || id <= 0) {
                    throw new BadRequestException("Danh sách mã Khoa (facultyIds) chứa giá trị không hợp lệ");
                }
                uniqueIds.add(id);
            }

            List<Faculty> foundFaculties = facultyRepository.findAllById(uniqueIds);
            Set<Integer> foundIds = foundFaculties == null
                    ? Set.of()
                    : foundFaculties.stream().map(Faculty::getId).filter(Objects::nonNull).collect(Collectors.toSet());
            for (Integer id : uniqueIds) {
                if (!foundIds.contains(id)) {
                    throw new ResourceNotFoundException("Không tìm thấy Khoa với ID: " + id);
                }
            }

            validatedFacultyIds = List.copyOf(uniqueIds);
            scopeValue = validatedFacultyIds.stream()
                    .map(String::valueOf)
                    .collect(Collectors.joining(","));
        }

        String status = normalizeStatus(request.getStatus());
        return new ValidatedBroadcast(title, content, topic, scope, scopeValue, validatedFacultyIds, status);
    }

    private String validateBroadcastScope(String rawScope) {
        if (rawScope == null || rawScope.isBlank()) {
            throw new BadRequestException("Phạm vi gửi thông báo (targetScope) không được để trống");
        }
        String upper = rawScope.trim().toUpperCase(Locale.ROOT);
        if (SCOPE_ALL.equals(upper) || SCOPE_FACULTY.equals(upper)) {
            return upper;
        }
        throw new BadRequestException(
                "Phạm vi gửi thông báo không hợp lệ: " + rawScope + ". Chỉ chấp nhận ALL hoặc FACULTY");
    }

    private String normalizeStatus(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            return STATUS_SENT;
        }
        String upper = rawStatus.trim().toUpperCase(Locale.ROOT);
        if (STATUS_DRAFT.equals(upper) || STATUS_SENT.equals(upper)) {
            return upper;
        }
        throw new BadRequestException("Trạng thái thông báo không hợp lệ: " + rawStatus + ". Chỉ chấp nhận DRAFT hoặc SENT");
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record ValidatedBroadcast(
            String title,
            String content,
            String topic,
            String targetScope,
            String scopeValue,
            List<Integer> facultyIds,
            String status
    ) {
    }
}
