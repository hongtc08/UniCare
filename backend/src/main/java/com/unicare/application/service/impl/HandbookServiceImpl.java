package com.unicare.application.service.impl;

import com.unicare.application.dto.HandbookSectionDto;
import com.unicare.application.dto.request.HandbookRequest;
import com.unicare.application.dto.response.HandbookResponse;
import com.unicare.application.service.HandbookService;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.common.util.HandbookContentUtils;
import com.unicare.common.util.ValidationUtils;
import com.unicare.domain.entity.Handbook;
import com.unicare.domain.entity.ManagementStaff;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.repository.HandbookRepository;
import com.unicare.domain.repository.ManagementStaffRepository;
import com.unicare.domain.repository.UserRepository;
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

    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final String STATUS_PUBLISHED = "PUBLISHED";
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

    private static final Set<String> ALLOWED_STATUSES = Set.of(STATUS_PUBLISHED, STATUS_HIDDEN);

    private final HandbookRepository handbookRepository;
    private final ManagementStaffRepository managementStaffRepository;
    private final UserRepository userRepository;

    public HandbookServiceImpl(
            HandbookRepository handbookRepository,
            ManagementStaffRepository managementStaffRepository,
            UserRepository userRepository) {
        this.handbookRepository = handbookRepository;
        this.managementStaffRepository = managementStaffRepository;
        this.userRepository = userRepository;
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
        if (id == null) {
            throw new BadRequestException("Mã ID bài viết cẩm nang không được để trống");
        }
        Handbook handbook = handbookRepository.findByIdWithPublisher(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bài viết cẩm nang với mã ID: " + id));
        if (!STATUS_PUBLISHED.equalsIgnoreCase(handbook.getStatus())) {
            throw new ResourceNotFoundException("Không tìm thấy bài viết cẩm nang với mã ID: " + id);
        }
        return HandbookResponse.fromEntity(handbook);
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
        if (id == null) {
            throw new BadRequestException("Mã ID bài viết cẩm nang không được để trống");
        }
        Handbook handbook = handbookRepository.findByIdWithPublisher(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bài viết cẩm nang với mã ID: " + id));
        return HandbookResponse.fromEntity(handbook);
    }

    @Override
    @Transactional
    public HandbookResponse createHandbook(HandbookRequest request, String currentUsername) {
        validateRequest(request);
        ResolvedHandbookContent resolved = resolveHandbookContent(request);
        ManagementStaff publisher = resolveOrCreateManagementStaff(currentUsername);

        String cleanTopic = validateAndNormalizeTopic(request.getTopic());
        String cleanStatus = (request.getStatus() == null || request.getStatus().isBlank())
                ? STATUS_PUBLISHED
                : validateAndNormalizeStatus(request.getStatus());

        Handbook handbook = Handbook.builder()
                .title(request.getTitle().trim())
                .content(resolved.markdownContent())
                .contentBlocks(resolved.blocksJson())
                .coverImageUrl(resolved.coverImageUrl())
                .topic(cleanTopic)
                .status(cleanStatus)
                .publishedAt(OffsetDateTime.now(VIETNAM_ZONE))
                .publisher(publisher)
                .build();

        Handbook saved = handbookRepository.save(handbook);
        return HandbookResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public HandbookResponse updateHandbook(Long id, HandbookRequest request, String currentUsername) {
        if (id == null) {
            throw new BadRequestException("Mã ID bài viết cẩm nang không được để trống");
        }
        validateRequest(request);
        ResolvedHandbookContent resolved = resolveHandbookContent(request);
        resolveOrCreateManagementStaff(currentUsername);

        Handbook existing = handbookRepository.findByIdWithPublisher(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bài viết cẩm nang với mã ID: " + id));

        existing.setTitle(request.getTitle().trim());
        existing.setContent(resolved.markdownContent());
        existing.setContentBlocks(resolved.blocksJson());
        existing.setCoverImageUrl(resolved.coverImageUrl());
        existing.setTopic(validateAndNormalizeTopic(request.getTopic()));
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            existing.setStatus(validateAndNormalizeStatus(request.getStatus()));
        }

        Handbook saved = handbookRepository.save(existing);
        return HandbookResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public HandbookResponse updateHandbookStatus(Long id, String status) {
        if (id == null) {
            throw new BadRequestException("Mã ID bài viết cẩm nang không được để trống");
        }
        String normalizedStatus = validateAndNormalizeStatus(status);
        Handbook existing = handbookRepository.findByIdWithPublisher(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bài viết cẩm nang với mã ID: " + id));

        existing.setStatus(normalizedStatus);
        Handbook saved = handbookRepository.save(existing);
        return HandbookResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public void deleteHandbook(Long id) {
        if (id == null) {
            throw new BadRequestException("Mã ID bài viết cẩm nang không được để trống");
        }
        Handbook existing = handbookRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bài viết cẩm nang với mã ID: " + id));
        handbookRepository.delete(existing);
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

    private String validateAndNormalizeStatus(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            throw new BadRequestException("Trạng thái bài viết không được để trống");
        }
        String normalized = rawStatus.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_STATUSES.contains(normalized)) {
            throw new BadRequestException("Trạng thái bài viết chỉ chấp nhận PUBLISHED hoặc HIDDEN");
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
        return validateAndNormalizeStatus(status);
    }

    private ManagementStaff resolveOrCreateManagementStaff(String currentUsername) {
        if (currentUsername == null || currentUsername.isBlank()) {
            throw new AccessDeniedException("Không xác định được tài khoản Phòng CTSV đang đăng nhập");
        }
        User user = userRepository.findByUsername(currentUsername.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản với tên đăng nhập: " + currentUsername));
        if (user.getRole() != Role.BAN_QUAN_LY) {
            throw new AccessDeniedException("Chỉ tài khoản Ban quản lý / Phòng CTSV mới có quyền quản trị cẩm nang");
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
