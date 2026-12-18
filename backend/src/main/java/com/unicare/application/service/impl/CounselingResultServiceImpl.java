package com.unicare.application.service.impl;

import com.unicare.application.dto.request.VerifyCounselingResultRequest;
import com.unicare.application.dto.response.CounselingResultResponse;
import com.unicare.application.service.CounselingResultService;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.MedicalCheckup;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.repository.MedicalCheckupRepository;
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
import java.util.Set;

/**
 * Triển khai nghiệp vụ tiếp nhận & xác nhận (verify) kết quả tư vấn tâm lý cho Phòng CTSV.
 */
@Service
public class CounselingResultServiceImpl implements CounselingResultService {

    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Set<String> ALLOWED_PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");

    private final MedicalCheckupRepository medicalCheckupRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    @Autowired
    public CounselingResultServiceImpl(
            MedicalCheckupRepository medicalCheckupRepository,
            UserRepository userRepository
    ) {
        this(medicalCheckupRepository, userRepository, Clock.system(VIETNAM_ZONE));
    }

    public CounselingResultServiceImpl(
            MedicalCheckupRepository medicalCheckupRepository,
            UserRepository userRepository,
            Clock clock
    ) {
        this.medicalCheckupRepository = medicalCheckupRepository;
        this.userRepository = userRepository;
        this.clock = clock != null ? clock : Clock.system(VIETNAM_ZONE);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CounselingResultResponse> getCompletedCounselingResults(
            String currentUsername,
            Boolean verified,
            String priorityLevel
    ) {
        authorizeManager(currentUsername);
        String normalizedPriority = normalizePriorityFilter(priorityLevel);

        List<MedicalCheckup> completedList = medicalCheckupRepository.findAllCompletedForCtsvWithDetails();
        if (completedList == null || completedList.isEmpty()) {
            return Collections.emptyList();
        }

        return completedList.stream()
                .filter(mc -> verified == null || mc.isCtsvVerified() == verified)
                .filter(mc -> normalizedPriority == null
                        || (mc.getPriorityLevel() != null
                        && normalizedPriority.equalsIgnoreCase(mc.getPriorityLevel().trim())))
                .map(CounselingResultResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional
    public CounselingResultResponse verifyCounselingResult(
            Long checkupId,
            VerifyCounselingResultRequest request,
            String currentUsername
    ) {
        User manager = authorizeManager(currentUsername);
        if (checkupId == null || checkupId <= 0) {
            throw new BadRequestException("Mã phiếu tư vấn không hợp lệ");
        }

        MedicalCheckup checkup = medicalCheckupRepository.findByIdForCtsvWithDetails(checkupId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu tư vấn với ID: " + checkupId));

        if (!checkup.isCompleted()) {
            throw new BadRequestException("Phiếu tư vấn chưa ở trạng thái hoàn tất (COMPLETED), chưa thể xác nhận tiếp nhận");
        }
        if (checkup.isCtsvVerified()) {
            throw new BadRequestException("Kết quả buổi tư vấn này đã được Phòng CTSV xác nhận tiếp nhận trước đó");
        }

        String note = request != null ? trimToNull(request.getCtsvNote()) : null;
        checkup.markCtsvVerified(manager, note, OffsetDateTime.now(clock));
        MedicalCheckup saved = medicalCheckupRepository.save(checkup);
        return CounselingResultResponse.fromEntity(saved != null ? saved : checkup);
    }

    private User authorizeManager(String currentUsername) {
        if (currentUsername == null || currentUsername.isBlank()) {
            throw new AccessDeniedException("Yêu cầu đăng nhập tài khoản Phòng CTSV để thực hiện thao tác này");
        }
        User user = userRepository.findByUsername(currentUsername.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản: " + currentUsername));
        if (user.getRole() != Role.BAN_QUAN_LY) {
            throw new AccessDeniedException("Chỉ Phòng CTSV / Ban quản lý mới được quyền tiếp nhận kết quả tư vấn tâm lý");
        }
        return user;
    }

    private String normalizePriorityFilter(String rawPriority) {
        String trimmed = trimToNull(rawPriority);
        if (trimmed == null || "ALL".equalsIgnoreCase(trimmed)) {
            return null;
        }
        String upper = trimmed.toUpperCase(Locale.ROOT);
        if (!ALLOWED_PRIORITIES.contains(upper)) {
            throw new BadRequestException(
                    "Mức độ ưu tiên không hợp lệ: " + rawPriority + ". Chỉ chấp nhận LOW, MEDIUM, HIGH hoặc CRITICAL");
        }
        return upper;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
