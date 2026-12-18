package com.unicare.application.service.impl;

import com.unicare.application.dto.request.CancelAppointmentRequest;
import com.unicare.application.dto.request.CreateAppointmentRequest;
import com.unicare.application.dto.request.RescheduleAppointmentRequest;
import com.unicare.application.dto.response.AppointmentResponse;
import com.unicare.application.dto.response.Dass21AiAnalysisResponse;
import com.unicare.application.service.AppointmentService;
import com.unicare.application.service.NotificationDispatchService;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.DuplicateResourceException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.Appointment;
import com.unicare.domain.entity.Dass21AiAnalysis;
import com.unicare.domain.entity.Dass21Result;
import com.unicare.domain.entity.Shift;
import com.unicare.domain.entity.Student;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Dass21Severity;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.ServiceType;
import com.unicare.domain.enums.ShiftStatus;
import com.unicare.domain.repository.AppointmentRepository;
import com.unicare.domain.repository.Dass21ResultRepository;
import com.unicare.domain.repository.ShiftRepository;
import com.unicare.domain.repository.UserRepository;
import com.unicare.infrastructure.scheduler.AppointmentScheduler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Dùng chung cho STUDENT, DOCTOR và MANAGER (Phòng CTSV)
 */
@Service
public class AppointmentServiceImpl implements AppointmentService {

    private static final String STATUS_CONFIRMED = "CONFIRMED";
    private static final String STATUS_CANCELED = "CANCELED";
    private static final String ACTOR_STUDENT = "STUDENT";
    private static final String ACTOR_DOCTOR = "DOCTOR";
    private static final String ACTOR_MANAGER = "MANAGER";
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter CODE_DATE_FORMAT = DateTimeFormatter.ofPattern("yyMMdd");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AppointmentRepository appointmentRepository;
    private final ShiftRepository shiftRepository;
    private final UserRepository userRepository;
    private final NotificationDispatchService notificationDispatchService;
    private final Dass21ResultRepository dass21ResultRepository;

    public AppointmentServiceImpl(
            AppointmentRepository appointmentRepository,
            ShiftRepository shiftRepository,
            UserRepository userRepository) {
        this(appointmentRepository, shiftRepository, userRepository, null, null);
    }

    public AppointmentServiceImpl(
            AppointmentRepository appointmentRepository,
            ShiftRepository shiftRepository,
            UserRepository userRepository,
            NotificationDispatchService notificationDispatchService) {
        this(appointmentRepository, shiftRepository, userRepository, notificationDispatchService, null);
    }

    @Autowired
    public AppointmentServiceImpl(
            AppointmentRepository appointmentRepository,
            ShiftRepository shiftRepository,
            UserRepository userRepository,
            NotificationDispatchService notificationDispatchService,
            Dass21ResultRepository dass21ResultRepository) {
        this.appointmentRepository = appointmentRepository;
        this.shiftRepository = shiftRepository;
        this.userRepository = userRepository;
        this.notificationDispatchService = notificationDispatchService;
        this.dass21ResultRepository = dass21ResultRepository;
    }

    @Override
    @Transactional
    public AppointmentResponse createAppointment(CreateAppointmentRequest request, String currentUsername) {
        if (request == null || request.getShiftId() == null) {
            throw new BadRequestException("Vui lòng chọn ca khám (shiftId)");
        }
        if (request.getReasonSymptoms() != null && request.getReasonSymptoms().trim().length() > 1000) {
            throw new BadRequestException("Triệu chứng / lý do khám không được vượt quá 1000 ký tự");
        }

        User currentUser = resolveCurrentUser(currentUsername);
        if (currentUser.getRole() != Role.SINH_VIEN) {
            throw new AccessDeniedException("Chỉ tài khoản sinh viên mới có quyền đặt lịch hẹn khám bệnh");
        }

        Student student = resolveStudent(currentUser);

        // Khóa bi quan (Pessimistic Lock - SELECT ... FOR UPDATE) trên dòng Shift để chống đặt trùng chỗ cuối cùng
        Shift shift = shiftRepository.findByIdForUpdate(request.getShiftId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy ca khám với mã ID: " + request.getShiftId()));

        validateShiftNotEndedOrPast(shift, "đặt");

        int currentBooked = shift.getBookedSlots() != null ? shift.getBookedSlots() : 0;
        if (shift.getStatus() == ShiftStatus.FULL || currentBooked >= shift.getMaxSlots()) {
            throw new BadRequestException("Ca khám đã đầy chỗ (hết slot khả dụng)");
        }

        // Chặn sinh viên đặt trùng ca khám hoặc trùng khung giờ trong ngày
        boolean alreadyBookedInShift = appointmentRepository.existsByStudentIdAndShiftIdAndStatus(
                student.getId(), shift.getId(), STATUS_CONFIRMED);
        if (alreadyBookedInShift) {
            throw new DuplicateResourceException("Sinh viên đã có một lịch hẹn đã xác nhận trong ca khám này");
        }

        boolean overlappingInDay = appointmentRepository.existsOverlappingAppointment(
                student.getId(),
                shift.getShiftDate(),
                shift.getStartTime(),
                shift.getEndTime(),
                STATUS_CONFIRMED
        );
        if (overlappingInDay) {
            throw new DuplicateResourceException(
                    "Sinh viên đã có lịch hẹn trùng khung giờ trong ngày " + shift.getShiftDate());
        }

        // Tăng booked_slots (chạm max_slots thì đổi ca sang FULL)
        int updatedBooked = currentBooked + 1;
        shift.setBookedSlots(updatedBooked);
        if (updatedBooked >= shift.getMaxSlots()) {
            shift.setStatus(ShiftStatus.FULL);
        }
        shiftRepository.save(shift);

        String cleanSymptoms = (request.getReasonSymptoms() != null && !request.getReasonSymptoms().trim().isEmpty())
                ? request.getReasonSymptoms().trim()
                : null;

        Appointment appointment = Appointment.builder()
                .appointmentCode(generateUniqueAppointmentCode())
                .student(student)
                .shift(shift)
                .reasonSymptoms(cleanSymptoms)
                .status(STATUS_CONFIRMED)
                .createdAt(OffsetDateTime.now())
                .isReminded(false)
                .build();

        Appointment savedAppointment = appointmentRepository.save(appointment);
        if (notificationDispatchService != null) {
            notificationDispatchService.notifyAppointmentBooked(savedAppointment);
            savedAppointment = remindImmediatelyIfWithinWindow(savedAppointment, shift);
        }
        return AppointmentResponse.fromEntity(savedAppointment);
    }

    @Override
    @Transactional
    public AppointmentResponse cancelAppointment(Long appointmentId, CancelAppointmentRequest request,
            String currentUsername) {
        if (request == null || request.getReason() == null || request.getReason().trim().isBlank()) {
            throw new BadRequestException("Lý do hủy lịch hẹn không được để trống");
        }

        User currentUser = resolveCurrentUser(currentUsername);
        Appointment appointment = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(
                        () -> new ResourceNotFoundException("Không tìm thấy lịch hẹn với mã ID: " + appointmentId));

        String actor = resolveActorAndValidateAccess(currentUser, appointment, "hủy");

        // Kiểm tra trạng thái cuộc hẹn
        if (!STATUS_CONFIRMED.equalsIgnoreCase(appointment.getStatus())) {
            throw new BadRequestException(
                    "Chỉ có thể hủy lịch hẹn đang ở trạng thái xác nhận (CONFIRMED). Trạng thái hiện tại: "
                            + appointment.getStatus());
        }

        // Lấy thông tin ca khám có lock để hoàn trả slot
        Shift shift = shiftRepository.findByIdForUpdate(appointment.getShift().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca khám của lịch hẹn"));

        validateShiftNotEndedOrPast(shift, "hủy");

        // Hoàn trả slot cho ca khám cũ: giảm booked_slots, mở lại ca nếu đang FULL
        int currentBooked = shift.getBookedSlots() != null ? shift.getBookedSlots() : 0;
        int updatedBooked = Math.max(0, currentBooked - 1);
        shift.setBookedSlots(updatedBooked);

        if (shift.getStatus() == ShiftStatus.FULL && updatedBooked < shift.getMaxSlots()) {
            shift.setStatus(ShiftStatus.OPEN);
        }
        shiftRepository.save(shift);

        // Cập nhật trạng thái lịch hẹn
        String cleanReason = request.getReason().trim();
        appointment.setStatus(STATUS_CANCELED);
        appointment.setCancelRescheduleReason(cleanReason);
        appointment.setCanceledBy(actor);

        Appointment savedAppointment = appointmentRepository.save(appointment);
        if (notificationDispatchService != null) {
            notificationDispatchService.notifyAppointmentCanceled(savedAppointment, actor, cleanReason);
        }
        return AppointmentResponse.fromEntity(savedAppointment);
    }

    @Override
    @Transactional
    public AppointmentResponse rescheduleAppointment(Long appointmentId, RescheduleAppointmentRequest request,
            String currentUsername) {
        if (request == null) {
            throw new BadRequestException("Dữ liệu yêu cầu dời lịch không hợp lệ");
        }
        if (request.getNewShiftId() == null) {
            throw new BadRequestException("Vui lòng chọn ca khám mới (newShiftId)");
        }
        if (request.getReason() == null || request.getReason().trim().isBlank()) {
            throw new BadRequestException("Lý do dời lịch hẹn không được để trống");
        }

        User currentUser = resolveCurrentUser(currentUsername);
        Appointment appointment = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(
                        () -> new ResourceNotFoundException("Không tìm thấy lịch hẹn với mã ID: " + appointmentId));

        String actor = resolveActorAndValidateAccess(currentUser, appointment, "dời");

        // Kiểm tra trạng thái cuộc hẹn cũ
        if (!STATUS_CONFIRMED.equalsIgnoreCase(appointment.getStatus())) {
            throw new BadRequestException(
                    "Chỉ có thể dời lịch hẹn đang ở trạng thái xác nhận (CONFIRMED). Trạng thái hiện tại: "
                            + appointment.getStatus());
        }

        Long oldShiftId = appointment.getShift().getId();
        if (oldShiftId.equals(request.getNewShiftId())) {
            throw new BadRequestException("Ca khám mới trùng với ca khám hiện tại của lịch hẹn");
        }

        // Khóa ca khám cũ để hoàn trả slot
        Shift oldShift = shiftRepository.findByIdForUpdate(oldShiftId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca khám hiện tại của lịch hẹn"));
        validateShiftNotEndedOrPast(oldShift, "dời");

        // Khóa ca khám mới để kiểm tra và trừ slot
        Shift newShift = shiftRepository.findByIdForUpdate(request.getNewShiftId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy ca khám mới với mã ID: " + request.getNewShiftId()));

        validateShiftNotEndedOrPast(newShift, "đăng ký dời sang");

        // Kiểm tra loại hình dịch vụ của ca khám phải tương thích
        if (oldShift.getShiftType() != newShift.getShiftType()) {
            throw new BadRequestException("Không thể dời sang ca khám khác loại hình dịch vụ ("
                    + oldShift.getShiftType() + " != " + newShift.getShiftType() + ")");
        }

        // Kiểm tra ca khám mới còn chỗ hay không
        int newShiftBooked = newShift.getBookedSlots() != null ? newShift.getBookedSlots() : 0;
        if (newShift.getStatus() == ShiftStatus.FULL || newShiftBooked >= newShift.getMaxSlots()) {
            throw new BadRequestException("Ca khám mới đã đầy chỗ (hết slot khả dụng)");
        }

        // Kiểm tra ràng buộc sinh viên đã có lịch CONFIRMED trong ca mới hoặc trùng khung giờ trong ngày hay chưa
        Long studentId = appointment.getStudent().getId();
        boolean alreadyBookedInNewShift = appointmentRepository.existsByStudentIdAndShiftIdAndStatus(studentId,
                newShift.getId(), STATUS_CONFIRMED);
        if (alreadyBookedInNewShift) {
            throw new DuplicateResourceException("Sinh viên đã có một lịch hẹn đã xác nhận trong ca khám mới này");
        }

        boolean overlappingInDay = appointmentRepository.existsOverlappingAppointmentExcludingId(
                studentId,
                appointment.getId(),
                newShift.getShiftDate(),
                newShift.getStartTime(),
                newShift.getEndTime(),
                STATUS_CONFIRMED
        );
        if (overlappingInDay) {
            throw new DuplicateResourceException(
                    "Sinh viên đã có lịch hẹn trùng khung giờ trong ngày " + newShift.getShiftDate());
        }

        // 1. Hoàn trả slot ca cũ
        int oldShiftBooked = oldShift.getBookedSlots() != null ? oldShift.getBookedSlots() : 0;
        int updatedOldBooked = Math.max(0, oldShiftBooked - 1);
        oldShift.setBookedSlots(updatedOldBooked);
        if (oldShift.getStatus() == ShiftStatus.FULL && updatedOldBooked < oldShift.getMaxSlots()) {
            oldShift.setStatus(ShiftStatus.OPEN);
        }
        shiftRepository.save(oldShift);

        // 2. Trừ slot ca mới
        int updatedNewBooked = newShiftBooked + 1;
        newShift.setBookedSlots(updatedNewBooked);
        if (updatedNewBooked >= newShift.getMaxSlots()) {
            newShift.setStatus(ShiftStatus.FULL);
        }
        shiftRepository.save(newShift);

        // 3. Cập nhật lịch hẹn sang ca mới
        String cleanReason = request.getReason().trim();
        appointment.setShift(newShift);
        appointment.setCancelRescheduleReason(cleanReason);
        appointment.setCanceledBy(actor);
        appointment.setIsReminded(false);

        Appointment savedAppointment = appointmentRepository.save(appointment);
        if (notificationDispatchService != null) {
            notificationDispatchService.notifyAppointmentRescheduled(savedAppointment, oldShift, actor, cleanReason);
            savedAppointment = remindImmediatelyIfWithinWindow(savedAppointment, newShift);
        }
        return AppointmentResponse.fromEntity(savedAppointment);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppointmentResponse> getStudentAppointments(String currentUsername, String status) {
        User currentUser = resolveCurrentUser(currentUsername);
        if (currentUser.getRole() != Role.SINH_VIEN) {
            throw new AccessDeniedException("Chỉ tài khoản sinh viên mới có quyền tra cứu danh sách lịch hẹn cá nhân");
        }

        List<Appointment> list;
        if (status != null && !status.trim().isEmpty() && !"ALL".equalsIgnoreCase(status.trim())) {
            list = appointmentRepository.findByStudentIdAndStatusWithDetails(currentUser.getId(), status.trim());
        } else {
            list = appointmentRepository.findByStudentIdWithDetails(currentUser.getId());
        }

        return list.stream()
                .map(AppointmentResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppointmentResponse> getDoctorAppointments(
            String currentUsername,
            LocalDate date,
            ServiceType serviceType,
            String status) {
        User currentUser = resolveCurrentUser(currentUsername);
        if (currentUser.getRole() != Role.NHAN_VIEN_Y_TE) {
            throw new AccessDeniedException(
                    "Chỉ tài khoản Bác sĩ / Nhân viên y tế mới có quyền tra cứu danh sách lịch hẹn phụ trách");
        }

        String normalizedStatus = (status != null && !status.trim().isEmpty()
                && !"ALL".equalsIgnoreCase(status.trim()))
                        ? status.trim()
                        : null;

        List<Appointment> appointments = appointmentRepository.findByStaffIdWithDetails(currentUser.getId());

        List<AppointmentResponse> responses = appointments.stream()
                .filter(a -> date == null || date.equals(a.getShift().getShiftDate()))
                .filter(a -> serviceType == null || serviceType == a.getShift().getShiftType())
                .filter(a -> normalizedStatus == null || normalizedStatus.equalsIgnoreCase(a.getStatus()))
                .map(AppointmentResponse::fromEntity)
                .toList();
        enrichWithLatestRiskFlags(responses);
        return responses;
    }

    @Override
    @Transactional(readOnly = true)
    public AppointmentResponse getAppointmentById(Long appointmentId, String currentUsername) {
        User currentUser = resolveCurrentUser(currentUsername);
        Appointment appointment = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(
                        () -> new ResourceNotFoundException("Không tìm thấy lịch hẹn với mã ID: " + appointmentId));

        if (currentUser.getRole() == Role.SINH_VIEN) {
            if (!appointment.getStudent().getId().equals(currentUser.getId())) {
                throw new AccessDeniedException("Sinh viên chỉ được phép xem thông tin lịch hẹn của chính mình");
            }
        } else if (currentUser.getRole() == Role.NHAN_VIEN_Y_TE) {
            if (!appointment.getShift().getStaff().getId().equals(currentUser.getId())) {
                throw new AccessDeniedException(
                        "Bác sĩ chỉ được phép xem thông tin lịch hẹn thuộc ca khám do mình phụ trách");
            }
        } else if (currentUser.getRole() != Role.BAN_QUAN_LY) {
            throw new AccessDeniedException("Người dùng không có quyền xem thông tin chi tiết lịch hẹn");
        }

        return AppointmentResponse.fromEntity(appointment);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppointmentResponse> getAdminAppointments(
            String currentUsername,
            String keyword,
            Long doctorId,
            Integer facultyId,
            LocalDate date,
            LocalTime startTime,
            String status
    ) {
        User currentUser = resolveCurrentUser(currentUsername);
        if (currentUser.getRole() != Role.BAN_QUAN_LY) {
            throw new AccessDeniedException(
                    "Chỉ Phòng CTSV / Ban quản lý mới có quyền giám sát toàn bộ lịch hẹn toàn trường");
        }

        String cleanKeyword = (keyword != null && !keyword.trim().isEmpty())
                ? keyword.trim().toLowerCase(Locale.ROOT)
                : null;
        String normalizedStatus = (status != null && !status.trim().isEmpty()
                && !"ALL".equalsIgnoreCase(status.trim()))
                ? status.trim()
                : null;

        List<Appointment> allAppointments = appointmentRepository.findAllWithDetailsForAdmin();
        if (allAppointments == null || allAppointments.isEmpty()) {
            return Collections.emptyList();
        }

        List<AppointmentResponse> responses = allAppointments.stream()
                .filter(a -> matchesAdminKeyword(a, cleanKeyword))
                .filter(a -> doctorId == null || (a.getShift() != null
                        && a.getShift().getStaff() != null
                        && doctorId.equals(a.getShift().getStaff().getId())))
                .filter(a -> facultyId == null || matchesFaculty(a, facultyId))
                .filter(a -> date == null || (a.getShift() != null && date.equals(a.getShift().getShiftDate())))
                .filter(a -> startTime == null || (a.getShift() != null && startTime.equals(a.getShift().getStartTime())))
                .filter(a -> normalizedStatus == null || normalizedStatus.equalsIgnoreCase(a.getStatus()))
                .map(AppointmentResponse::fromEntity)
                .toList();
        enrichWithLatestRiskFlags(responses);
        return responses;
    }

    private void enrichWithLatestRiskFlags(List<AppointmentResponse> responses) {
        if (dass21ResultRepository == null || responses.isEmpty()) {
            return;
        }
        List<Long> studentIds = responses.stream()
                .map(AppointmentResponse::getStudentId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (studentIds.isEmpty()) {
            return;
        }

        List<Dass21Result> results = dass21ResultRepository
                .findAllByStudentIdInWithAnalysisOrderByTestDateDesc(studentIds);
        Map<Long, Dass21Result> latestByStudent = new HashMap<>();
        for (Dass21Result result : results) {
            if (result.getStudent() != null && result.getStudent().getId() != null) {
                latestByStudent.putIfAbsent(result.getStudent().getId(), result);
            }
        }

        for (AppointmentResponse response : responses) {
            Dass21Result latest = response.getStudentId() != null
                    ? latestByStudent.get(response.getStudentId())
                    : null;
            applyRiskMetadata(response, latest);
        }
    }

    private void applyRiskMetadata(AppointmentResponse response, Dass21Result latest) {
        if (latest == null) {
            response.setHasRiskFlag(false);
            response.setLatestRiskFlags(Collections.emptyList());
            response.setLatestRecommendationLevel(null);
            return;
        }
        Dass21AiAnalysis analysis = latest.getAiAnalysis();
        List<String> flags = analysis != null
                ? Dass21AiAnalysisResponse.parseStringList(analysis.getRiskFlags())
                : Collections.emptyList();
        String recommendationLevel = analysis != null ? analysis.getRecommendationLevel() : null;
        boolean hasFlag = !flags.isEmpty()
                || "URGENT".equalsIgnoreCase(recommendationLevel)
                || hasUrgentDass21Severity(latest);

        response.setHasRiskFlag(hasFlag);
        response.setLatestRiskFlags(flags);
        response.setLatestRecommendationLevel(recommendationLevel);
    }

    private boolean hasUrgentDass21Severity(Dass21Result result) {
        return isUrgentLevel(result.getDepressionLevel())
                || isUrgentLevel(result.getAnxietyLevel())
                || isUrgentLevel(result.getStressLevel());
    }

    private boolean isUrgentLevel(String rawLevel) {
        return Dass21Severity.fromLabelOrCode(rawLevel)
                .map(Dass21Severity::isCounselingUrgent)
                .orElse(false);
    }

    private boolean matchesAdminKeyword(Appointment appointment, String cleanKeyword) {
        if (cleanKeyword == null) {
            return true;
        }
        if (appointment.getAppointmentCode() != null
                && appointment.getAppointmentCode().toLowerCase(Locale.ROOT).contains(cleanKeyword)) {
            return true;
        }
        Student student = appointment.getStudent();
        if (student == null) {
            return false;
        }
        if (student.getStudentCode() != null
                && student.getStudentCode().toLowerCase(Locale.ROOT).contains(cleanKeyword)) {
            return true;
        }
        User studentUser = student.getUser();
        return studentUser != null
                && studentUser.getFullName() != null
                && studentUser.getFullName().toLowerCase(Locale.ROOT).contains(cleanKeyword);
    }

    private boolean matchesFaculty(Appointment appointment, Integer facultyId) {
        Student student = appointment.getStudent();
        if (student == null || student.getAcademicClass() == null || student.getAcademicClass().getFaculty() == null) {
            return false;
        }
        return facultyId.equals(student.getAcademicClass().getFaculty().getId());
    }

    private User resolveCurrentUser(String currentUsername) {
        if (currentUsername == null || currentUsername.isBlank()) {
            throw new AccessDeniedException("Yêu cầu đăng nhập để thực hiện thao tác này");
        }
        return userRepository.findByUsername(currentUsername.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản: " + currentUsername));
    }

    private Student resolveStudent(User currentUser) {
        if (currentUser.getStudent() != null) {
            return currentUser.getStudent();
        }
        return Student.builder()
                .id(currentUser.getId())
                .user(currentUser)
                .studentCode(currentUser.getUsername())
                .build();
    }

    private String generateUniqueAppointmentCode() {
        String datePart = LocalDate.now().format(CODE_DATE_FORMAT);
        String code;
        do {
            int randomSuffix = SECURE_RANDOM.nextInt(9999) + 1;
            code = "LH" + datePart + String.format("%04d", randomSuffix);
        } while (appointmentRepository.findByAppointmentCode(code).isPresent());
        return code;
    }

    private String resolveActorAndValidateAccess(User currentUser, Appointment appointment, String actionName) {
        if (currentUser.getRole() == Role.SINH_VIEN) {
            if (!appointment.getStudent().getId().equals(currentUser.getId())) {
                throw new AccessDeniedException("Sinh viên chỉ được phép " + actionName + " lịch hẹn của chính mình");
            }
            return ACTOR_STUDENT;
        }

        if (currentUser.getRole() == Role.NHAN_VIEN_Y_TE) {
            if (!appointment.getShift().getStaff().getId().equals(currentUser.getId())) {
                throw new AccessDeniedException(
                        "Bác sĩ chỉ được phép " + actionName + " lịch hẹn thuộc ca khám do mình phụ trách");
            }
            return ACTOR_DOCTOR;
        }

        if (currentUser.getRole() == Role.BAN_QUAN_LY) {
            return ACTOR_MANAGER;
        }

        throw new AccessDeniedException("Người dùng không có quyền thực hiện thao tác " + actionName + " lịch hẹn");
    }

    private void validateShiftNotEndedOrPast(Shift shift, String actionName) {
        if (shift.getStatus() == ShiftStatus.ENDED) {
            throw new BadRequestException("Không thể " + actionName + " lịch hẹn của ca khám đã kết thúc");
        }

        LocalDate today = LocalDate.now(VIETNAM_ZONE);
        LocalTime now = LocalTime.now(VIETNAM_ZONE);

        if (shift.getShiftDate().isBefore(today) ||
                (shift.getShiftDate().isEqual(today) && shift.getEndTime().isBefore(now))) {
            throw new BadRequestException("Không thể " + actionName + " lịch hẹn của ca khám đã diễn ra trong quá khứ");
        }
    }

    // Đặt hoặc dời sát giờ (<= 2h) thì nhắc ngay để tránh bỏ sót giữa chu kỳ Scheduler 1 phút
    private Appointment remindImmediatelyIfWithinWindow(Appointment savedAppointment, Shift shift) {
        LocalDateTime now = LocalDateTime.now(VIETNAM_ZONE);
        LocalDateTime shiftStart = LocalDateTime.of(shift.getShiftDate(), shift.getStartTime());
        if (shiftStart.isAfter(now)
                && !shiftStart.isAfter(now.plusMinutes(AppointmentScheduler.REMINDER_WINDOW_MINUTES))) {
            notificationDispatchService.notifyAppointmentReminder2Hours(savedAppointment);
            savedAppointment.setIsReminded(true);
            return appointmentRepository.save(savedAppointment);
        }
        return savedAppointment;
    }
}
