package com.unicare.application.service.impl;

import com.unicare.application.dto.request.CreateMedicalCheckupRequest;
import com.unicare.application.dto.request.CreateTransferRecordRequest;
import com.unicare.application.dto.request.UpdateMedicalCheckupRequest;
import com.unicare.application.dto.response.MedicalCheckupDetailResponse;
import com.unicare.application.dto.response.TransferReferralPrintResponse;
import com.unicare.application.service.MedicalCheckupService;
import com.unicare.application.service.NotificationDispatchService;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.DuplicateResourceException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.Appointment;
import com.unicare.domain.entity.HealthInsurance;
import com.unicare.domain.entity.HealthRecord;
import com.unicare.domain.entity.MedicalCheckup;
import com.unicare.domain.entity.MedicalStaff;
import com.unicare.domain.entity.Student;
import com.unicare.domain.entity.TransferRecord;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.repository.AppointmentRepository;
import com.unicare.domain.repository.HealthInsuranceRepository;
import com.unicare.domain.repository.HealthRecordRepository;
import com.unicare.domain.repository.MedicalCheckupRepository;
import com.unicare.domain.repository.MedicalStaffRepository;
import com.unicare.domain.repository.TransferRecordRepository;
import com.unicare.domain.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class MedicalCheckupServiceImpl implements MedicalCheckupService {

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String APPOINTMENT_STATUS_CONFIRMED = "CONFIRMED";
    public static final String APPOINTMENT_STATUS_COMPLETED = "COMPLETED";
    public static final String CHECKUP_TYPE_PSYCHOLOGICAL = "PSYCHOLOGICAL";
    public static final String PRIORITY_LOW = "LOW";
    public static final String PRIORITY_MEDIUM = "MEDIUM";
    public static final String PRIORITY_HIGH = "HIGH";
    public static final String PRIORITY_CRITICAL = "CRITICAL";

    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter CODE_DATE_FORMAT = DateTimeFormatter.ofPattern("yyMMdd");
    private static final DateTimeFormatter DEADLINE_FORMAT = DateTimeFormatter.ofPattern("HH:mm 'ngày' dd/MM/yyyy");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Comparator<MedicalCheckup> TIMELINE_COMPARATOR = Comparator
            .comparing(
                    (MedicalCheckup mc) -> mc.getCompletedAt() != null ? mc.getCompletedAt() : mc.getCreatedAt(),
                    Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(MedicalCheckup::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(MedicalCheckup::getId, Comparator.nullsLast(Comparator.reverseOrder()));

    private final MedicalCheckupRepository medicalCheckupRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final MedicalStaffRepository medicalStaffRepository;
    private final TransferRecordRepository transferRecordRepository;
    private final HealthRecordRepository healthRecordRepository;
    private final HealthInsuranceRepository healthInsuranceRepository;
    private final NotificationDispatchService notificationDispatchService;

    @Value("${app.checkup.edit-grace-minutes:15}")
    private int editGraceMinutes = 15;

    private Clock clock = Clock.system(VIETNAM_ZONE);

    public void setEditGraceMinutes(int editGraceMinutes) {
        this.editGraceMinutes = editGraceMinutes;
    }

    public void setClock(Clock clock) {
        this.clock = clock != null ? clock : Clock.system(VIETNAM_ZONE);
    }

    public MedicalCheckupServiceImpl(
            MedicalCheckupRepository medicalCheckupRepository,
            UserRepository userRepository) {
        this(medicalCheckupRepository, userRepository, null, null, null, null, null, null);
    }

    public MedicalCheckupServiceImpl(
            MedicalCheckupRepository medicalCheckupRepository,
            UserRepository userRepository,
            AppointmentRepository appointmentRepository,
            MedicalStaffRepository medicalStaffRepository) {
        this(medicalCheckupRepository, userRepository, appointmentRepository, medicalStaffRepository, null, null, null, null);
    }

    public MedicalCheckupServiceImpl(
            MedicalCheckupRepository medicalCheckupRepository,
            UserRepository userRepository,
            AppointmentRepository appointmentRepository,
            MedicalStaffRepository medicalStaffRepository,
            TransferRecordRepository transferRecordRepository,
            HealthRecordRepository healthRecordRepository,
            HealthInsuranceRepository healthInsuranceRepository) {
        this(
                medicalCheckupRepository,
                userRepository,
                appointmentRepository,
                medicalStaffRepository,
                transferRecordRepository,
                healthRecordRepository,
                healthInsuranceRepository,
                null
        );
    }

    @Autowired
    public MedicalCheckupServiceImpl(
            MedicalCheckupRepository medicalCheckupRepository,
            UserRepository userRepository,
            AppointmentRepository appointmentRepository,
            MedicalStaffRepository medicalStaffRepository,
            TransferRecordRepository transferRecordRepository,
            HealthRecordRepository healthRecordRepository,
            HealthInsuranceRepository healthInsuranceRepository,
            NotificationDispatchService notificationDispatchService) {
        this.medicalCheckupRepository = medicalCheckupRepository;
        this.userRepository = userRepository;
        this.appointmentRepository = appointmentRepository;
        this.medicalStaffRepository = medicalStaffRepository;
        this.transferRecordRepository = transferRecordRepository;
        this.healthRecordRepository = healthRecordRepository;
        this.healthInsuranceRepository = healthInsuranceRepository;
        this.notificationDispatchService = notificationDispatchService;
    }

    @Override
    @Transactional
    public MedicalCheckupDetailResponse createCheckup(CreateMedicalCheckupRequest request, String currentUsername) {
        if (request == null) {
            throw new BadRequestException("Dữ liệu tiếp nhận và lập phiếu tư vấn tâm lý không được để trống");
        }
        if (request.getAppointmentId() == null) {
            throw new BadRequestException("Vui lòng chọn lịch hẹn tư vấn (appointmentId) để lập phiếu tư vấn tâm lý");
        }

        User currentUser = resolveCurrentUser(currentUsername);
        validateCounselorRole(currentUser, "tiếp nhận và lập phiếu tư vấn tâm lý");
        MedicalStaff currentStaff = resolveMedicalStaff(currentUser);

        Appointment appointment = appointmentRepository.findByIdWithDetails(request.getAppointmentId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy lịch hẹn tư vấn với ID: " + request.getAppointmentId()));

        if (appointment.getShift() == null
                || appointment.getShift().getStaff() == null
                || !appointment.getShift().getStaff().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException(
                    "Chỉ Chuyên gia tâm lý phụ trách ca tư vấn mới có quyền tiếp nhận lịch hẹn này");
        }

        Optional<MedicalCheckup> existingCheckup = medicalCheckupRepository
                .findByAppointmentIdWithDetails(appointment.getId());
        if (existingCheckup.isPresent()) {
            throw new DuplicateResourceException(
                    "Lịch hẹn này đã được tiếp nhận và lập phiếu tư vấn tâm lý trước đó (Mã phiếu: "
                            + existingCheckup.get().getCheckupCode() + ")");
        }

        if (!APPOINTMENT_STATUS_CONFIRMED.equalsIgnoreCase(appointment.getStatus())) {
            throw new BadRequestException(
                    "Chỉ có thể tiếp nhận lịch hẹn đang ở trạng thái Đã xác nhận (CONFIRMED). Trạng thái hiện tại: "
                            + appointment.getStatus());
        }

        validateShiftEditDeadline(appointment, "lập phiếu tư vấn");

        Student student = appointment.getStudent();
        if (student == null) {
            throw new BadRequestException("Lịch hẹn không có thông tin sinh viên hợp lệ");
        }

        if (request.getStudentId() != null && !request.getStudentId().equals(student.getId())) {
            throw new BadRequestException("Thông tin sinh viên (studentId) không khớp với lịch hẹn");
        }

        if (request.getStudentCode() != null && !request.getStudentCode().isBlank()
                && student.getStudentCode() != null
                && !request.getStudentCode().trim().equalsIgnoreCase(student.getStudentCode())) {
            throw new BadRequestException("Mã số sinh viên (studentCode) không khớp với lịch hẹn");
        }

        validatePsychologicalCheckupType(request.getCheckupType());

        String initialSymptoms = trimToNull(request.getSymptoms());
        if (initialSymptoms == null && appointment.getReasonSymptoms() != null
                && !appointment.getReasonSymptoms().isBlank()) {
            initialSymptoms = appointment.getReasonSymptoms().trim();
        }

        String targetStatus = normalizeStatus(request.getStatus());
        String normalizedPriority = normalizePriorityLevel(request.getPriorityLevel());

        MedicalCheckup checkup = MedicalCheckup.builder()
                .checkupCode(generateUniqueCheckupCode())
                .student(student)
                .staff(currentStaff)
                .appointment(appointment)
                .checkupType(CHECKUP_TYPE_PSYCHOLOGICAL)
                .symptoms(initialSymptoms)
                .diagnosisNotes(trimToNull(request.getDiagnosisNotes()))
                .treatmentSuggestions(trimToNull(request.getTreatmentSuggestions()))
                .priorityLevel(normalizedPriority)
                .schoolSupportSuggestion(trimToNull(request.getSchoolSupportSuggestion()))
                .status(STATUS_DRAFT)
                .createdAt(OffsetDateTime.now(VIETNAM_ZONE))
                .build();

        if (STATUS_COMPLETED.equals(targetStatus)) {
            applyCompletion(checkup);
        }

        MedicalCheckup savedCheckup = medicalCheckupRepository.save(checkup);
        notifyIfCompleted(savedCheckup);
        return buildResponse(savedCheckup, false);
    }

    @Override
    @Transactional
    public MedicalCheckupDetailResponse updateCheckup(Long checkupId, UpdateMedicalCheckupRequest request,
            String currentUsername) {
        if (request == null) {
            throw new BadRequestException("Dữ liệu cập nhật phiếu tư vấn tâm lý không được để trống");
        }

        User currentUser = resolveCurrentUser(currentUsername);
        validateCounselorRole(currentUser, "cập nhật phiếu tư vấn tâm lý");

        MedicalCheckup checkup = medicalCheckupRepository.findByIdWithDetails(checkupId)
                .orElseThrow(
                        () -> new ResourceNotFoundException("Không tìm thấy phiếu tư vấn tâm lý với ID: " + checkupId));

        validateAssignedCounselor(checkup, currentUser, "cập nhật phiếu tư vấn tâm lý này");
        validateCheckupEditable(checkup, "chỉnh sửa");
        validateShiftEditDeadline(checkup.getAppointment(), "cập nhật phiếu tư vấn");

        validatePsychologicalCheckupType(request.getCheckupType());
        checkup.setCheckupType(CHECKUP_TYPE_PSYCHOLOGICAL);
        checkup.setSymptoms(trimToNull(request.getSymptoms()));
        checkup.setDiagnosisNotes(trimToNull(request.getDiagnosisNotes()));
        checkup.setTreatmentSuggestions(trimToNull(request.getTreatmentSuggestions()));
        checkup.setPriorityLevel(normalizePriorityLevel(request.getPriorityLevel()));
        checkup.setSchoolSupportSuggestion(trimToNull(request.getSchoolSupportSuggestion()));

        String targetStatus = normalizeStatus(request.getStatus());
        if (STATUS_COMPLETED.equals(targetStatus)) {
            applyCompletion(checkup);
        } else {
            checkup.setStatus(STATUS_DRAFT);
        }

        MedicalCheckup savedCheckup = medicalCheckupRepository.save(checkup);
        notifyIfCompleted(savedCheckup);
        return buildResponse(savedCheckup, false);
    }

    @Override
    @Transactional
    public MedicalCheckupDetailResponse completeCheckup(Long checkupId, String currentUsername) {
        User currentUser = resolveCurrentUser(currentUsername);
        validateCounselorRole(currentUser, "hoàn tất phiếu tư vấn tâm lý");

        MedicalCheckup checkup = medicalCheckupRepository.findByIdWithDetails(checkupId)
                .orElseThrow(
                        () -> new ResourceNotFoundException("Không tìm thấy phiếu tư vấn tâm lý với ID: " + checkupId));

        validateAssignedCounselor(checkup, currentUser, "hoàn tất phiếu tư vấn tâm lý này");
        validateCheckupEditable(checkup, "hoàn tất lại hoặc chỉnh sửa");
        validateShiftEditDeadline(checkup.getAppointment(), "hoàn tất phiếu tư vấn");

        applyCompletion(checkup);

        MedicalCheckup savedCheckup = medicalCheckupRepository.save(checkup);
        notifyIfCompleted(savedCheckup);
        return buildResponse(savedCheckup, false);
    }

    private void notifyIfCompleted(MedicalCheckup savedCheckup) {
        if (notificationDispatchService != null
                && savedCheckup != null
                && STATUS_COMPLETED.equalsIgnoreCase(savedCheckup.getStatus())) {
            notificationDispatchService.notifyCounselingCompleted(savedCheckup);
        }
    }

    @Override
    @Transactional
    public void deleteCheckup(Long checkupId, String currentUsername) {
        User currentUser = resolveCurrentUser(currentUsername);
        validateCounselorRole(currentUser, "xóa phiếu tư vấn tâm lý");

        MedicalCheckup checkup = medicalCheckupRepository.findByIdWithDetails(checkupId)
                .orElseThrow(
                        () -> new ResourceNotFoundException("Không tìm thấy phiếu tư vấn tâm lý với ID: " + checkupId));

        validateAssignedCounselor(checkup, currentUser, "xóa phiếu tư vấn tâm lý này");
        validateCheckupEditable(checkup, "xóa");

        medicalCheckupRepository.delete(checkup);
    }

    @Override
    @Transactional(readOnly = true)
    public MedicalCheckupDetailResponse getCheckupByAppointment(Long appointmentId, String currentUsername) {
        User currentUser = resolveCurrentUser(currentUsername);

        MedicalCheckup checkup = medicalCheckupRepository.findByAppointmentIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy phiếu tư vấn tâm lý cho lịch hẹn với ID: " + appointmentId));

        if (currentUser.getRole() == Role.SINH_VIEN) {
            if (checkup.getStudent() == null || !checkup.getStudent().getId().equals(currentUser.getId())) {
                throw new AccessDeniedException(
                        "Sinh viên chỉ được phép xem thông tin phiếu tư vấn tâm lý của chính mình");
            }
            return buildResponse(checkup, true);
        }

        return buildResponse(checkup, false);
    }

    @Override
    @Transactional(readOnly = true)
    public MedicalCheckupDetailResponse getCheckupDetail(Long checkupId, String currentUsername) {
        User currentUser = resolveCurrentUser(currentUsername);

        MedicalCheckup checkup = medicalCheckupRepository.findByIdWithDetails(checkupId)
                .orElseThrow(
                        () -> new ResourceNotFoundException("Không tìm thấy phiếu tư vấn tâm lý với ID: " + checkupId));

        if (currentUser.getRole() == Role.SINH_VIEN) {
            if (checkup.getStudent() == null || !checkup.getStudent().getId().equals(currentUser.getId())) {
                throw new AccessDeniedException(
                        "Sinh viên chỉ được phép xem thông tin phiếu tư vấn tâm lý của chính mình");
            }
            return buildResponse(checkup, true);
        }

        return buildResponse(checkup, false);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MedicalCheckupDetailResponse> getStudentMedicalHistory(String currentUsername,
            Long requestedStudentId) {
        User currentUser = resolveCurrentUser(currentUsername);

        Long targetStudentId;
        if (currentUser.getRole() == Role.SINH_VIEN) {
            if (requestedStudentId != null && !requestedStudentId.equals(currentUser.getId())) {
                throw new AccessDeniedException(
                        "Sinh viên tuyệt đối không được phép xem lịch sử tư vấn của sinh viên khác");
            }
            targetStudentId = currentUser.getId();
        } else if (currentUser.getRole() == Role.BAN_QUAN_LY) {
            if (requestedStudentId == null) {
                throw new BadRequestException(
                        "Phòng CTSV vui lòng truyền mã ID sinh viên (studentId) để xem lịch sử tư vấn tâm lý");
            }
            targetStudentId = requestedStudentId;
        } else {
            throw new AccessDeniedException(
                    "Chỉ tài khoản sinh viên hoặc Phòng CTSV mới có quyền xem lịch sử tư vấn tâm lý");
        }

        List<MedicalCheckup> checkups = medicalCheckupRepository
                .findCompletedTimelineByStudentIdWithDetails(targetStudentId);
        if (checkups == null || checkups.isEmpty()) {
            return Collections.emptyList();
        }

        boolean maskForStudent = currentUser.getRole() == Role.SINH_VIEN;
        return checkups.stream()
                .filter(mc -> mc.isCompleted()
                        && mc.getStudent() != null
                        && targetStudentId.equals(mc.getStudent().getId()))
                .sorted(TIMELINE_COMPARATOR)
                .map(mc -> buildResponse(mc, maskForStudent))
                .toList();
    }

    @Override
    @Transactional
    public MedicalCheckupDetailResponse createTransferRecord(
            Long checkupId,
            CreateTransferRecordRequest request,
            String currentUsername) {
        if (request == null) {
            throw new BadRequestException("Dữ liệu lập phiếu đề xuất khám chuyên sâu không được để trống");
        }

        String cleanHospital = trimToNull(request.getTargetHospital());
        if (cleanHospital == null) {
            throw new BadRequestException("Cơ sở / Bệnh viện chuyên khoa tiếp nhận không được để trống");
        }
        if (cleanHospital.length() > 150) {
            throw new BadRequestException("Tên cơ sở / bệnh viện chuyên khoa không được vượt quá 150 ký tự");
        }

        String cleanTransferReason = trimToNull(request.getTransferReason());
        if (cleanTransferReason == null) {
            throw new BadRequestException("Lý do đề xuất khám chuyên sâu không được để trống");
        }

        String cleanCondition = trimToNull(request.getCurrentCondition());
        if (cleanCondition == null) {
            throw new BadRequestException("Tình trạng tâm lý hiện tại của sinh viên không được để trống");
        }

        OffsetDateTime transferredAt = request.getTransferredAt() != null
                ? request.getTransferredAt()
                : OffsetDateTime.now(VIETNAM_ZONE);

        User currentUser = resolveCurrentUser(currentUsername);
        validateCounselorRole(currentUser, "lập phiếu đề xuất khám chuyên sâu");

        MedicalCheckup checkup = medicalCheckupRepository.findByIdWithDetails(checkupId)
                .orElseThrow(
                        () -> new ResourceNotFoundException("Không tìm thấy phiếu tư vấn tâm lý với ID: " + checkupId));

        validateAssignedCounselor(checkup, currentUser, "lập phiếu đề xuất khám chuyên sâu cho phiếu tư vấn này");

        boolean alreadyHasTransfer = checkup.getTransferRecord() != null
                || (transferRecordRepository != null && transferRecordRepository.existsByMedicalCheckupId(checkupId));
        if (alreadyHasTransfer) {
            throw new DuplicateResourceException(
                    "Phiếu đề xuất khám chuyên sâu đã được xác nhận và khóa chỉ đọc, không thể lập lại hoặc chỉnh sửa");
        }

        validateCheckupEditable(checkup, "lập phiếu đề xuất khám chuyên sâu");
        validateShiftEditDeadline(checkup.getAppointment(), "lập phiếu đề xuất khám chuyên sâu");

        if (checkup.getSymptoms() == null || checkup.getSymptoms().isBlank()) {
            checkup.setSymptoms(cleanCondition);
        }
        if (checkup.getDiagnosisNotes() == null || checkup.getDiagnosisNotes().isBlank()) {
            checkup.setDiagnosisNotes(cleanTransferReason);
        }
        if (checkup.getPriorityLevel() == null || checkup.getPriorityLevel().isBlank()) {
            checkup.setPriorityLevel(PRIORITY_HIGH);
        }

        TransferRecord transferRecord = TransferRecord.builder()
                .recordCode(generateUniqueTransferRecordCode())
                .medicalCheckup(checkup)
                .targetHospital(cleanHospital)
                .transferReason(cleanTransferReason)
                .currentCondition(cleanCondition)
                .transferredAt(transferredAt)
                .build();

        if (transferRecordRepository != null) {
            transferRecord = transferRecordRepository.save(transferRecord);
        }
        checkup.setTransferRecord(transferRecord);

        checkup.markCompleted(transferredAt);
        Appointment appointment = checkup.getAppointment();
        if (appointment != null) {
            appointment.setStatus(APPOINTMENT_STATUS_COMPLETED);
            if (appointmentRepository != null) {
                appointmentRepository.save(appointment);
            }
        }

        MedicalCheckup savedCheckup = medicalCheckupRepository.save(checkup);
        notifyIfCompleted(savedCheckup);
        return buildResponse(savedCheckup, false);
    }

    @Override
    @Transactional(readOnly = true)
    public TransferReferralPrintResponse getTransferReferralPaper(Long checkupId, String currentUsername) {
        User currentUser = resolveCurrentUser(currentUsername);

        MedicalCheckup checkup = medicalCheckupRepository.findByIdWithDetails(checkupId)
                .orElseThrow(
                        () -> new ResourceNotFoundException("Không tìm thấy phiếu tư vấn tâm lý với ID: " + checkupId));

        if (currentUser.getRole() == Role.SINH_VIEN) {
            if (checkup.getStudent() == null || !checkup.getStudent().getId().equals(currentUser.getId())) {
                throw new AccessDeniedException(
                        "Sinh viên chỉ được phép xem hoặc xuất phiếu đề xuất khám chuyên sâu của chính mình");
            }
            if (!checkup.isCtsvVerified()) {
                throw new AccessDeniedException(
                        "Kết quả buổi tư vấn đang chờ Phòng CTSV xác nhận, chưa thể xuất phiếu đề xuất khám chuyên sâu");
            }
        }

        TransferRecord transferRecord = checkup.getTransferRecord();
        if (transferRecord == null && transferRecordRepository != null) {
            transferRecord = transferRecordRepository.findByMedicalCheckupId(checkupId).orElse(null);
        }
        if (transferRecord == null) {
            throw new ResourceNotFoundException(
                    "Phiếu tư vấn tâm lý (ID: " + checkupId + ") chưa có phiếu đề xuất khám chuyên sâu");
        }

        Long studentId = checkup.getStudent() != null ? checkup.getStudent().getId() : null;
        HealthRecord healthRecord = (studentId != null && healthRecordRepository != null)
                ? healthRecordRepository.findByStudentId(studentId).orElse(null)
                : null;
        HealthInsurance insurance = (studentId != null && healthInsuranceRepository != null)
                ? healthInsuranceRepository.findByStudentIdWithDetails(studentId)
                        .or(() -> healthInsuranceRepository.findByStudentId(studentId))
                        .orElse(null)
                : null;

        return TransferReferralPrintResponse.fromEntities(checkup, transferRecord, healthRecord, insurance);
    }

    private void applyCompletion(MedicalCheckup checkup) {
        validateRequiredFieldsForCompletion(checkup);

        checkup.markCompleted(OffsetDateTime.now(VIETNAM_ZONE));

        Appointment appointment = checkup.getAppointment();
        if (appointment != null) {
            appointment.setStatus(APPOINTMENT_STATUS_COMPLETED);
            if (appointmentRepository != null) {
                appointmentRepository.save(appointment);
            }
        }
    }

    private void validateRequiredFieldsForCompletion(MedicalCheckup checkup) {
        if (checkup.getSymptoms() == null || checkup.getSymptoms().isBlank()) {
            throw new BadRequestException(
                    "Vui lòng nhập tình trạng / biểu hiện tâm lý (symptoms) trước khi hoàn tất phiếu tư vấn tâm lý");
        }
        if (checkup.getDiagnosisNotes() == null || checkup.getDiagnosisNotes().isBlank()) {
            throw new BadRequestException(
                    "Vui lòng nhập tóm tắt buổi tư vấn (diagnosisNotes) trước khi hoàn tất phiếu tư vấn tâm lý");
        }
        if (checkup.getTreatmentSuggestions() == null || checkup.getTreatmentSuggestions().isBlank()) {
            throw new BadRequestException(
                    "Vui lòng nhập đề xuất hướng giải tỏa / hỗ trợ (treatmentSuggestions) trước khi hoàn tất phiếu tư vấn tâm lý");
        }
        if (checkup.getPriorityLevel() == null || checkup.getPriorityLevel().isBlank()) {
            throw new BadRequestException("Vui lòng chọn mức độ ưu tiên hỗ trợ trước khi hoàn tất phiếu tư vấn tâm lý");
        }
    }

    private String normalizePriorityLevel(String rawPriority) {
        if (rawPriority == null || rawPriority.isBlank()) {
            return null;
        }
        String upper = rawPriority.trim().toUpperCase(Locale.ROOT);
        if (PRIORITY_LOW.equals(upper)
                || PRIORITY_MEDIUM.equals(upper)
                || PRIORITY_HIGH.equals(upper)
                || PRIORITY_CRITICAL.equals(upper)) {
            return upper;
        }
        throw new BadRequestException("Mức độ ưu tiên hỗ trợ không hợp lệ: "
                + rawPriority + ". Chỉ chấp nhận LOW, MEDIUM, HIGH hoặc CRITICAL");
    }

    private void validatePsychologicalCheckupType(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            return;
        }
        String upper = rawType.trim().toUpperCase(Locale.ROOT);
        if (CHECKUP_TYPE_PSYCHOLOGICAL.equals(upper)
                || "TU_VAN_TAM_LY".equals(upper)
                || "TAM_LY".equals(upper)) {
            return;
        }
        throw new BadRequestException("Hệ thống hiện chỉ hỗ trợ Phiếu tư vấn tâm lý (PSYCHOLOGICAL)");
    }

    private void validateCounselorRole(User currentUser, String actionText) {
        if (currentUser.getRole() == Role.BAN_QUAN_LY) {
            throw new AccessDeniedException("Ban quản lý không có quyền " + actionText);
        }
        if (currentUser.getRole() != Role.NHAN_VIEN_Y_TE) {
            throw new AccessDeniedException("Chỉ tài khoản Chuyên gia tâm lý mới có quyền " + actionText);
        }
    }

    private void validateAssignedCounselor(MedicalCheckup checkup, User currentUser, String actionText) {
        if (checkup.getStaff() == null || !checkup.getStaff().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("Chỉ Chuyên gia tâm lý phụ trách ca tư vấn mới có quyền " + actionText);
        }
    }

    private void validateCheckupEditable(MedicalCheckup checkup, String actionText) {
        if (!checkup.isEditable()) {
            throw new BadRequestException(
                    "Phiếu tư vấn tâm lý đã hoàn tất (COMPLETED), hồ sơ đã bị khóa Read-only vĩnh viễn và không thể "
                            + actionText);
        }
    }

    private OffsetDateTime resolveEditDeadline(Appointment appointment) {
        if (appointment == null || appointment.getShift() == null) {
            return null;
        }
        LocalDate shiftDate = appointment.getShift().getShiftDate();
        LocalTime endTime = appointment.getShift().getEndTime();
        if (shiftDate == null || endTime == null) {
            return null;
        }
        int effectiveGrace = Math.max(0, this.editGraceMinutes);
        return ZonedDateTime.of(shiftDate, endTime, VIETNAM_ZONE)
                .plusMinutes(effectiveGrace)
                .toOffsetDateTime();
    }

    private void validateShiftEditDeadline(Appointment appointment, String actionText) {
        OffsetDateTime deadline = resolveEditDeadline(appointment);
        if (deadline == null) {
            return;
        }
        OffsetDateTime now = OffsetDateTime.now(this.clock).atZoneSameInstant(VIETNAM_ZONE).toOffsetDateTime();
        if (now.isAfter(deadline)) {
            throw new BadRequestException(
                    "Đã quá thời hạn " + actionText + " cho ca tư vấn này (đóng lúc "
                            + deadline.atZoneSameInstant(VIETNAM_ZONE).format(DEADLINE_FORMAT) + ").");
        }
    }

    private MedicalCheckupDetailResponse buildResponse(MedicalCheckup checkup, boolean maskForStudent) {
        MedicalCheckupDetailResponse response = maskForStudent
                ? MedicalCheckupDetailResponse.fromEntityForStudent(checkup)
                : MedicalCheckupDetailResponse.fromEntity(checkup);
        if (response == null) {
            return null;
        }
        int effectiveGrace = Math.max(0, this.editGraceMinutes);
        OffsetDateTime deadline = resolveEditDeadline(checkup.getAppointment());
        OffsetDateTime now = OffsetDateTime.now(this.clock).atZoneSameInstant(VIETNAM_ZONE).toOffsetDateTime();
        response.setEditGraceMinutes(effectiveGrace);
        response.setEditDeadline(deadline);
        response.setEditLockedByTime(deadline != null && now.isAfter(deadline));
        return response;
    }

    private MedicalStaff resolveMedicalStaff(User currentUser) {
        if (currentUser.getMedicalStaff() != null) {
            return currentUser.getMedicalStaff();
        }
        if (medicalStaffRepository != null) {
            return medicalStaffRepository.findById(currentUser.getId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Không tìm thấy hồ sơ Chuyên gia tâm lý của tài khoản: " + currentUser.getUsername()));
        }
        throw new ResourceNotFoundException(
                "Không tìm thấy hồ sơ Chuyên gia tâm lý của tài khoản: " + currentUser.getUsername());
    }

    private String normalizeStatus(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            return STATUS_DRAFT;
        }
        String upper = rawStatus.trim().toUpperCase(Locale.ROOT);
        if (STATUS_DRAFT.equals(upper) || "NHAP".equals(upper)) {
            return STATUS_DRAFT;
        }
        if (STATUS_COMPLETED.equals(upper) || "DA_HOAN_TAT".equals(upper)) {
            return STATUS_COMPLETED;
        }
        throw new BadRequestException(
                "Trạng thái phiếu tư vấn tâm lý không hợp lệ: " + rawStatus + ". Chỉ chấp nhận DRAFT hoặc COMPLETED");
    }

    private String generateUniqueCheckupCode() {
        String datePart = LocalDate.now(VIETNAM_ZONE).format(CODE_DATE_FORMAT);
        for (int attempt = 0; attempt < 20; attempt++) {
            int rand = SECURE_RANDOM.nextInt(10000);
            String candidate = String.format("PK%s%04d", datePart, rand);
            if (!medicalCheckupRepository.existsByCheckupCode(candidate)) {
                return candidate;
            }
        }
        long fallback = System.currentTimeMillis() % 10000L;
        return String.format("PK%s%04d", datePart, fallback);
    }

    private String generateUniqueTransferRecordCode() {
        String datePart = LocalDate.now(VIETNAM_ZONE).format(CODE_DATE_FORMAT);
        for (int attempt = 0; attempt < 20; attempt++) {
            int rand = SECURE_RANDOM.nextInt(10000);
            String candidate = String.format("CV%s%04d", datePart, rand);
            if (transferRecordRepository == null || !transferRecordRepository.existsByRecordCode(candidate)) {
                return candidate;
            }
        }
        long fallback = System.currentTimeMillis() % 10000L;
        return String.format("CV%s%04d", datePart, fallback);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private User resolveCurrentUser(String currentUsername) {
        if (currentUsername == null || currentUsername.isBlank()) {
            throw new AccessDeniedException("Yêu cầu đăng nhập để thực hiện thao tác này");
        }
        return userRepository.findByUsername(currentUsername.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản: " + currentUsername));
    }
}
