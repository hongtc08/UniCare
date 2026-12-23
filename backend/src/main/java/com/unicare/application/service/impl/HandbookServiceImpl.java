package com.unicare.application.service.impl;

import com.unicare.application.dto.HandbookSectionDto;
import com.unicare.application.dto.request.HandbookRequest;
import com.unicare.application.dto.response.HandbookResponse;
import com.unicare.application.service.HandbookService;
import com.unicare.application.service.NotificationDispatchService;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.common.util.HandbookContentUtils;
import com.unicare.common.util.ValidationUtils;
import com.unicare.domain.entity.Handbook;
import com.unicare.domain.entity.ManagementStaff;
import com.unicare.domain.entity.Notification;
import com.unicare.domain.entity.NotificationRecipient;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.repository.HandbookRepository;
import com.unicare.domain.repository.ManagementStaffRepository;
import com.unicare.domain.repository.NotificationRecipientRepository;
import com.unicare.domain.repository.NotificationRepository;
import com.unicare.domain.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class HandbookServiceImpl implements HandbookService {

    private static final Logger log = LoggerFactory.getLogger(HandbookServiceImpl.class);

    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_PUBLISHED = "PUBLISHED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_HIDDEN = "HIDDEN";

    public static final Set<String> ALLOWED_TOPICS = Set.of(
            "STRESS_MANAGEMENT",
            "RELAXATION",
            "SLEEP_HYGIENE",
            "ANXIETY_COPING",
            "EMOTION_BALANCE"
    );

    private static final Set<String> LEGACY_REMOVED_TOPICS = Set.of(
            "FIRST_AID",
            "EPIDEMIC_PREVENTION"
    );

    private static final Set<String> ALL_VALID_STATUSES = Set.of(
            STATUS_PENDING,
            STATUS_PUBLISHED,
            STATUS_REJECTED,
            STATUS_HIDDEN
    );

    private static final Set<String> VISIBILITY_TOGGLE_STATUSES = Set.of(
            STATUS_PUBLISHED,
            STATUS_HIDDEN
    );

    private static final String NOTIFICATION_TYPE_HANDBOOK_REVIEW = "HANDBOOK_REVIEW";
    private static final String TOPIC_HANDBOOK_APPROVED = "HANDBOOK_APPROVED";
    private static final String TOPIC_HANDBOOK_REJECTED = "HANDBOOK_REJECTED";
    private static final int MAX_REJECT_REASON_LENGTH = 1000;
    private static final int MAX_NOTIFICATION_TITLE_LENGTH = 200;

    private final HandbookRepository handbookRepository;
    private final ManagementStaffRepository managementStaffRepository;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationRecipientRepository notificationRecipientRepository;
    private final NotificationDispatchService notificationDispatchService;

    public HandbookServiceImpl(
            HandbookRepository handbookRepository,
            ManagementStaffRepository managementStaffRepository,
            UserRepository userRepository) {
        this(handbookRepository, managementStaffRepository, userRepository, null, null, null);
    }

    public HandbookServiceImpl(
            HandbookRepository handbookRepository,
            ManagementStaffRepository managementStaffRepository,
            UserRepository userRepository,
            NotificationRepository notificationRepository,
            NotificationRecipientRepository notificationRecipientRepository) {
        this(handbookRepository, managementStaffRepository, userRepository,
                notificationRepository, notificationRecipientRepository, null);
    }

    @Autowired
    public HandbookServiceImpl(
            HandbookRepository handbookRepository,
            ManagementStaffRepository managementStaffRepository,
            UserRepository userRepository,
            NotificationDispatchService notificationDispatchService) {
        this(handbookRepository, managementStaffRepository, userRepository,
                null, null, notificationDispatchService);
    }

    private HandbookServiceImpl(
            HandbookRepository handbookRepository,
            ManagementStaffRepository managementStaffRepository,
            UserRepository userRepository,
            NotificationRepository notificationRepository,
            NotificationRecipientRepository notificationRecipientRepository,
            NotificationDispatchService notificationDispatchService) {
        this.handbookRepository = handbookRepository;
        this.managementStaffRepository = managementStaffRepository;
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
        this.notificationRecipientRepository = notificationRecipientRepository;
        this.notificationDispatchService = notificationDispatchService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<HandbookResponse> getPublishedHandbooks(String keyword, String topic) {
        String cleanKeyword = normalizeFilterText(keyword);
        String cleanTopic = normalizeOptionalTopicFilter(topic);
        return handbookRepository.searchHandbooks(cleanKeyword, cleanTopic, STATUS_PUBLISHED)
                .stream()
                .map(HandbookResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public HandbookResponse getPublishedHandbookById(Long id) {
        requireHandbookId(id);
        Handbook handbook = findHandbookOrThrow(id);
        if (!STATUS_PUBLISHED.equalsIgnoreCase(handbook.getStatus())) {
            throw new ResourceNotFoundException("Không tìm thấy bài viết cẩm nang với mã ID: " + id);
        }
        return HandbookResponse.fromEntity(handbook);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HandbookResponse> getDoctorHandbooks(
            String currentUsername,
            String keyword,
            String topic,
            String status) {
        User doctor = resolveDoctorUser(currentUsername);
        String cleanKeyword = normalizeFilterText(keyword);
        String cleanTopic = normalizeOptionalTopicFilter(topic);
        String cleanStatus = normalizeOptionalStatusFilter(status);
        return handbookRepository.searchHandbooksByAuthor(doctor.getId(), cleanKeyword, cleanTopic, cleanStatus)
                .stream()
                .map(HandbookResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public HandbookResponse getDoctorHandbookById(Long id, String currentUsername) {
        requireHandbookId(id);
        User doctor = resolveDoctorUser(currentUsername);
        Handbook handbook = findHandbookOrThrow(id);
        validateDoctorOwnership(handbook, doctor);
        return HandbookResponse.fromEntity(handbook);
    }

    @Override
    @Transactional
    public HandbookResponse createDoctorHandbook(HandbookRequest request, String currentUsername) {
        validateRequest(request);
        ResolvedHandbookContent resolved = resolveHandbookContent(request);
        User doctor = resolveDoctorUser(currentUsername);
        String cleanTopic = validateAndNormalizeTopic(request.getTopic());

        Handbook handbook = Handbook.builder()
                .title(request.getTitle().trim())
                .content(resolved.markdownContent())
                .contentBlocks(resolved.blocksJson())
                .coverImageUrl(resolved.coverImageUrl())
                .topic(cleanTopic)
                .status(STATUS_PENDING)
                .publishedAt(null)
                .publisher(null)
                .author(doctor)
                .rejectReason(null)
                .build();

        Handbook saved = handbookRepository.save(handbook);
        notifyAdminsAboutSubmission(saved, doctor, false);
        return HandbookResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public HandbookResponse updateDoctorHandbook(Long id, HandbookRequest request, String currentUsername) {
        requireHandbookId(id);
        validateRequest(request);
        ResolvedHandbookContent resolved = resolveHandbookContent(request);
        User doctor = resolveDoctorUser(currentUsername);

        Handbook existing = findHandbookOrThrow(id);
        validateDoctorOwnership(existing, doctor);

        String currentStatus = existing.getStatus() != null
                ? existing.getStatus().trim().toUpperCase(Locale.ROOT)
                : "";
        if (!STATUS_PENDING.equals(currentStatus) && !STATUS_REJECTED.equals(currentStatus)) {
            throw new BadRequestException(
                    "Chỉ có thể chỉnh sửa bài viết đang chờ duyệt (PENDING) hoặc bị từ chối (REJECTED)"
            );
        }

        existing.setTitle(request.getTitle().trim());
        existing.setContent(resolved.markdownContent());
        existing.setContentBlocks(resolved.blocksJson());
        existing.setCoverImageUrl(resolved.coverImageUrl());
        existing.setTopic(validateAndNormalizeTopic(request.getTopic()));
        existing.setStatus(STATUS_PENDING);
        existing.setRejectReason(null);
        existing.setPublisher(null);
        existing.setPublishedAt(null);

        Handbook saved = handbookRepository.save(existing);
        if (STATUS_REJECTED.equals(currentStatus)) {
            notifyAdminsAboutSubmission(saved, doctor, true);
        }
        return HandbookResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HandbookResponse> getAllHandbooksForAdmin(String keyword, String topic, String status) {
        String cleanKeyword = normalizeFilterText(keyword);
        String cleanTopic = normalizeOptionalTopicFilter(topic);
        String cleanStatus = normalizeOptionalStatusFilter(status);
        return handbookRepository.searchHandbooks(cleanKeyword, cleanTopic, cleanStatus)
                .stream()
                .map(HandbookResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public HandbookResponse getHandbookByIdForAdmin(Long id) {
        requireHandbookId(id);
        return HandbookResponse.fromEntity(findHandbookOrThrow(id));
    }

    @Override
    @Transactional
    public HandbookResponse approveHandbook(Long id, String reviewerUsername) {
        requireHandbookId(id);
        ManagementStaff reviewer = resolveOrCreateManagementStaff(reviewerUsername);
        Handbook existing = findHandbookOrThrow(id);

        if (!STATUS_PENDING.equalsIgnoreCase(existing.getStatus())) {
            throw new BadRequestException(
                    "Chỉ có thể duyệt bài viết đang ở trạng thái chờ duyệt (PENDING). Trạng thái hiện tại: "
                            + existing.getStatus()
            );
        }

        existing.setStatus(STATUS_PUBLISHED);
        existing.setPublisher(reviewer);
        existing.setPublishedAt(OffsetDateTime.now(VIETNAM_ZONE));
        existing.setRejectReason(null);

        Handbook saved = handbookRepository.save(existing);
        notifyAuthorAboutReview(saved, reviewer.getUser(), true, null);
        return HandbookResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public HandbookResponse rejectHandbook(Long id, String rejectReason, String reviewerUsername) {
        requireHandbookId(id);
        String cleanReason = validateRejectReason(rejectReason);
        ManagementStaff reviewer = resolveOrCreateManagementStaff(reviewerUsername);
        Handbook existing = findHandbookOrThrow(id);

        if (!STATUS_PENDING.equalsIgnoreCase(existing.getStatus())) {
            throw new BadRequestException(
                    "Chỉ có thể từ chối bài viết đang ở trạng thái chờ duyệt (PENDING). Trạng thái hiện tại: "
                            + existing.getStatus()
            );
        }

        existing.setStatus(STATUS_REJECTED);
        existing.setPublisher(reviewer);
        existing.setPublishedAt(OffsetDateTime.now(VIETNAM_ZONE));
        existing.setRejectReason(cleanReason);

        Handbook saved = handbookRepository.save(existing);
        notifyAuthorAboutReview(saved, reviewer.getUser(), false, cleanReason);
        return HandbookResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public HandbookResponse updateHandbookStatus(Long id, String status) {
        requireHandbookId(id);
        String normalizedStatus = validateVisibilityToggleStatus(status);
        Handbook existing = findHandbookOrThrow(id);

        String currentStatus = existing.getStatus() != null
                ? existing.getStatus().trim().toUpperCase(Locale.ROOT)
                : "";
        if (!VISIBILITY_TOGGLE_STATUSES.contains(currentStatus)) {
            throw new BadRequestException(
                    "Bài viết ở trạng thái " + existing.getStatus()
                            + " phải được xử lý qua chức năng Duyệt hoặc Từ chối"
            );
        }

        existing.setStatus(normalizedStatus);
        Handbook saved = handbookRepository.save(existing);
        return HandbookResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public void deleteHandbook(Long id) {
        requireHandbookId(id);
        Handbook existing = handbookRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bài viết cẩm nang với mã ID: " + id));
        handbookRepository.delete(existing);
    }

    private void notifyAdminsAboutSubmission(Handbook handbook, User author, boolean isResubmission) {
        if (notificationDispatchService == null) {
            return;
        }
        try {
            notificationDispatchService.notifyHandbookSubmitted(handbook, author, isResubmission);
        } catch (Exception ex) {
            log.warn("Không thể gửi thông báo nộp cẩm nang #{} cho Phòng CTSV: {}",
                    handbook.getId(), ex.getMessage());
        }
    }

    private void notifyAuthorAboutReview(Handbook handbook, User reviewer, boolean approved, String rejectReason) {
        User author = handbook.getAuthor();
        if (author == null || author.getId() == null) {
            return;
        }
        if (notificationDispatchService != null) {
            try {
                notificationDispatchService.notifyHandbookReviewed(handbook, author, approved, rejectReason);
            } catch (Exception ex) {
                log.warn("Không thể gửi thông báo duyệt cẩm nang #{} cho tác giả: {}",
                        handbook.getId(), ex.getMessage());
            }
            return;
        }
        if (notificationRepository == null || notificationRecipientRepository == null) {
            return;
        }
        try {
            String rawTitle = approved
                    ? "Bài cẩm nang đã được duyệt: " + handbook.getTitle()
                    : "Bài cẩm nang bị từ chối: " + handbook.getTitle();
            String safeTitle = rawTitle.length() > MAX_NOTIFICATION_TITLE_LENGTH
                    ? rawTitle.substring(0, MAX_NOTIFICATION_TITLE_LENGTH - 3) + "..."
                    : rawTitle;
            String content = approved
                    ? "Bài viết cẩm nang \"" + handbook.getTitle()
                            + "\" của bạn đã được Phòng CTSV phê duyệt và xuất bản tới sinh viên."
                    : "Bài viết cẩm nang \"" + handbook.getTitle()
                            + "\" của bạn đã bị từ chối. Lý do: " + rejectReason
                            + ". Bạn có thể chỉnh sửa và gửi duyệt lại.";

            Notification notification = Notification.builder()
                    .type(NOTIFICATION_TYPE_HANDBOOK_REVIEW)
                    .topic(approved ? TOPIC_HANDBOOK_APPROVED : TOPIC_HANDBOOK_REJECTED)
                    .title(safeTitle)
                    .content(content)
                    .targetScope("PERSONAL")
                    .status("SENT")
                    .author(reviewer)
                    .createdAt(OffsetDateTime.now(VIETNAM_ZONE))
                    .build();
            Notification savedNotif = notificationRepository.save(notification);

            NotificationRecipient recipient = NotificationRecipient.builder()
                    .notification(savedNotif)
                    .user(author)
                    .isRead(false)
                    .isPushed(false)
                    .build();
            notificationRecipientRepository.save(recipient);
        } catch (Exception ex) {
            log.warn("Không thể gửi thông báo duyệt cẩm nang #{} cho tác giả: {}",
                    handbook.getId(), ex.getMessage());
        }
    }

    private void requireHandbookId(Long id) {
        if (id == null) {
            throw new BadRequestException("Mã ID bài viết cẩm nang không được để trống");
        }
    }

    private Handbook findHandbookOrThrow(Long id) {
        return handbookRepository.findByIdWithPublisher(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bài viết cẩm nang với mã ID: " + id));
    }

    private void validateDoctorOwnership(Handbook handbook, User doctor) {
        if (handbook.getAuthor() == null || !doctor.getId().equals(handbook.getAuthor().getId())) {
            throw new AccessDeniedException("Chuyên gia chỉ được phép xem hoặc chỉnh sửa bài viết cẩm nang do chính mình tạo");
        }
    }

    private void validateRequest(HandbookRequest request) {
        if (request == null) {
            throw new BadRequestException("Dữ liệu bài viết cẩm nang không được để trống");
        }
        if (request.getTitle() == null || request.getTitle().trim().isEmpty()) {
            throw new BadRequestException("Tiêu đề bài viết không được để trống");
        }
        if (request.getTitle().trim().length() > 200) {
            throw new BadRequestException("Tiêu đề bài viết không được vượt quá 200 ký tự");
        }
        if (request.getTopic() == null || request.getTopic().trim().isEmpty()) {
            throw new BadRequestException("Chủ đề bài viết không được để trống");
        }
    }

    private String validateRejectReason(String rejectReason) {
        if (rejectReason == null || rejectReason.trim().isEmpty()) {
            throw new BadRequestException("Lý do từ chối bài viết không được để trống");
        }
        String trimmed = rejectReason.trim();
        if (trimmed.length() > MAX_REJECT_REASON_LENGTH) {
            throw new BadRequestException("Lý do từ chối không được vượt quá " + MAX_REJECT_REASON_LENGTH + " ký tự");
        }
        return trimmed;
    }

    private ResolvedHandbookContent resolveHandbookContent(HandbookRequest request) {
        List<HandbookSectionDto> normalizedSections = HandbookContentUtils.normalizeSections(request.getSections());
        String markdownContent;
        if (!normalizedSections.isEmpty()) {
            markdownContent = HandbookContentUtils.serializeSectionsToMarkdown(normalizedSections);
            if (markdownContent.isBlank()) {
                throw new BadRequestException("Nội dung bài viết không được để trống");
            }
        } else if (request.getContent() != null && !request.getContent().trim().isEmpty()) {
            markdownContent = request.getContent().trim();
            normalizedSections = HandbookContentUtils.parseMarkdownToSections(markdownContent);
        } else {
            throw new BadRequestException("Nội dung bài viết không được để trống");
        }

        String blocksJson = HandbookContentUtils.toJson(normalizedSections);
        String coverImageUrl = resolveCoverImageUrl(request.getCoverImageUrl(), normalizedSections);
        return new ResolvedHandbookContent(markdownContent, blocksJson, coverImageUrl);
    }

    private String resolveCoverImageUrl(String rawCoverImageUrl, List<HandbookSectionDto> sections) {
        String explicitCover = ValidationUtils.optionalBoundedText(rawCoverImageUrl, 500, "Đường dẫn ảnh bìa");
        if (explicitCover != null) {
            return explicitCover;
        }
        String firstImage = HandbookContentUtils.extractFirstImageUrl(sections);
        return (firstImage != null && firstImage.length() <= 500) ? firstImage : null;
    }

    private record ResolvedHandbookContent(String markdownContent, String blocksJson, String coverImageUrl) {
    }

    private String validateAndNormalizeTopic(String rawTopic) {
        String normalized = rawTopic.trim().toUpperCase(Locale.ROOT);
        if (LEGACY_REMOVED_TOPICS.contains(normalized)) {
            throw new BadRequestException("Chủ đề '" + normalized + "' đã bị loại bỏ. Vui lòng chọn chủ đề sức khỏe tinh thần hợp lệ");
        }
        if (!ALLOWED_TOPICS.contains(normalized)) {
            throw new BadRequestException("Chủ đề cẩm nang không hợp lệ. Các chủ đề hỗ trợ: " + String.join(", ", ALLOWED_TOPICS));
        }
        return normalized;
    }

    private String validateVisibilityToggleStatus(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            throw new BadRequestException("Trạng thái bài viết không được để trống");
        }
        String normalized = rawStatus.trim().toUpperCase(Locale.ROOT);
        if (!VISIBILITY_TOGGLE_STATUSES.contains(normalized)) {
            throw new BadRequestException("Trạng thái hiển thị bài viết chỉ chấp nhận PUBLISHED hoặc HIDDEN");
        }
        return normalized;
    }

    private String normalizeFilterText(String value) {
        return value == null ? "" : value.trim();
    }

    private String normalizeOptionalTopicFilter(String topic) {
        if (topic == null || topic.isBlank()) {
            return "";
        }
        return validateAndNormalizeTopic(topic);
    }

    private String normalizeOptionalStatusFilter(String status) {
        if (status == null || status.isBlank()) {
            return "";
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if (!ALL_VALID_STATUSES.contains(normalized)) {
            throw new BadRequestException("Trạng thái lọc không hợp lệ (chỉ chấp nhận PENDING, PUBLISHED, REJECTED hoặc HIDDEN)");
        }
        return normalized;
    }

    private User resolveDoctorUser(String currentUsername) {
        if (currentUsername == null || currentUsername.isBlank()) {
            throw new AccessDeniedException("Không xác định được tài khoản Chuyên gia tâm lý đang đăng nhập");
        }
        User user = userRepository.findByUsername(currentUsername.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản với tên đăng nhập: " + currentUsername));
        if (user.getRole() != Role.NHAN_VIEN_Y_TE) {
            throw new AccessDeniedException("Chỉ Chuyên gia tâm lý mới có quyền soạn thảo bài viết cẩm nang");
        }
        return user;
    }

    private ManagementStaff resolveOrCreateManagementStaff(String currentUsername) {
        if (currentUsername == null || currentUsername.isBlank()) {
            throw new AccessDeniedException("Không xác định được tài khoản Phòng CTSV đang đăng nhập");
        }
        User user = userRepository.findByUsername(currentUsername.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản với tên đăng nhập: " + currentUsername));
        if (user.getRole() != Role.BAN_QUAN_LY) {
            throw new AccessDeniedException("Chỉ tài khoản Ban quản lý / Phòng CTSV mới có quyền kiểm duyệt cẩm nang");
        }
        return managementStaffRepository.findById(user.getId())
                .orElseGet(() -> {
                    String rawCode = user.getUsername() != null ? user.getUsername().trim() : String.valueOf(user.getId());
                    String staffCode = rawCode.length() > 10 ? rawCode.substring(0, 10) : rawCode;
                    ManagementStaff created = ManagementStaff.builder()
                            .user(user)
                            .staffCode(staffCode)
                            .build();
                    return managementStaffRepository.save(created);
                });
    }
}
