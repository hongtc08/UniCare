/**
 * Lớp cài đặt nghiệp vụ Thiết lập lịch trực & Mở khung giờ tư vấn tâm lý 30 phút (ShiftService - UC-11).
 */
package com.unicare.application.service.impl;

import com.unicare.application.dto.request.BulkShiftRequest;
import com.unicare.application.dto.request.ShiftRequest;
import com.unicare.application.dto.response.DoctorOptionResponse;
import com.unicare.application.dto.response.FacilityResponse;
import com.unicare.application.dto.response.ShiftResponse;
import com.unicare.application.service.ShiftService;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.DuplicateResourceException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.MedicalStaff;
import com.unicare.domain.entity.Shift;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.ServiceType;
import com.unicare.domain.enums.ShiftStatus;
import com.unicare.domain.enums.UserStatus;
import com.unicare.domain.repository.MedicalStaffRepository;
import com.unicare.domain.repository.ShiftRepository;
import com.unicare.domain.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ShiftServiceImpl implements ShiftService {

    public static final String SESSION_MORNING = "MORNING";
    public static final String SESSION_AFTERNOON = "AFTERNOON";
    public static final String MODE_FULL_SESSION = "FULL_SESSION";
    public static final String MODE_CUSTOM_SLOTS = "CUSTOM_SLOTS";
    public static final int DEFAULT_MAX_SLOTS = 1;

    private static final DateTimeFormatter SLOT_TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    public static final List<TimeSlot> MORNING_SLOTS = List.of(
            TimeSlot.of(7, 30, 8, 0),
            TimeSlot.of(8, 0, 8, 30),
            TimeSlot.of(8, 30, 9, 0),
            TimeSlot.of(9, 0, 9, 30),
            TimeSlot.of(9, 30, 10, 0),
            TimeSlot.of(10, 0, 10, 30),
            TimeSlot.of(10, 30, 11, 0),
            TimeSlot.of(11, 0, 11, 30)
    );

    public static final List<TimeSlot> AFTERNOON_SLOTS = List.of(
            TimeSlot.of(13, 0, 13, 30),
            TimeSlot.of(13, 30, 14, 0),
            TimeSlot.of(14, 0, 14, 30),
            TimeSlot.of(14, 30, 15, 0),
            TimeSlot.of(15, 0, 15, 30),
            TimeSlot.of(15, 30, 16, 0),
            TimeSlot.of(16, 0, 16, 30),
            TimeSlot.of(16, 30, 17, 0)
    );

    private final ShiftRepository shiftRepository;
    private final UserRepository userRepository;
    private final MedicalStaffRepository medicalStaffRepository;

    public ShiftServiceImpl(
            ShiftRepository shiftRepository,
            UserRepository userRepository,
            MedicalStaffRepository medicalStaffRepository
    ) {
        this.shiftRepository = shiftRepository;
        this.userRepository = userRepository;
        this.medicalStaffRepository = medicalStaffRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FacilityResponse> getFacilities() {
        return List.of(
                new FacilityResponse(ShiftResponse.DEFAULT_FACILITY_ID, ShiftResponse.DEFAULT_FACILITY_NAME)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftResponse> getShifts(
            LocalDate date,
            LocalDate fromDate,
            LocalDate toDate,
            Long doctorId,
            ServiceType serviceType,
            ShiftStatus status,
            String room
    ) {
        return getShifts(date, fromDate, toDate, doctorId, serviceType, status, room, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftResponse> getShifts(
            LocalDate date,
            LocalDate fromDate,
            LocalDate toDate,
            Long doctorId,
            ServiceType serviceType,
            ShiftStatus status,
            String room,
            Long facilityId
    ) {
        if (fromDate != null && toDate != null && toDate.isBefore(fromDate)) {
            throw new BadRequestException("Ngày kết thúc tìm kiếm không được nhỏ hơn ngày bắt đầu.");
        }

        String cleanRoom = (room != null && !room.trim().isEmpty() && !"ALL".equalsIgnoreCase(room.trim()))
                ? room.trim().toLowerCase(Locale.ROOT)
                : null;

        List<Shift> shifts = shiftRepository.findAllWithDoctor();
        return shifts.stream()
                .filter(s -> date == null || date.equals(s.getShiftDate()))
                .filter(s -> fromDate == null || !s.getShiftDate().isBefore(fromDate))
                .filter(s -> toDate == null || !s.getShiftDate().isAfter(toDate))
                .filter(s -> doctorId == null || (s.getStaff() != null && doctorId.equals(s.getStaff().getId())))
                .filter(s -> serviceType == null || serviceType == s.getShiftType())
                .filter(s -> status == null || status == s.getStatus())
                .filter(s -> cleanRoom == null || (s.getRoom() != null && s.getRoom().toLowerCase(Locale.ROOT).contains(cleanRoom)))
                .map(ShiftResponse::fromEntity)
                .filter(s -> facilityId == null || facilityId.equals(s.getFacilityId()))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftResponse> getAvailableShifts(
            LocalDate date,
            LocalDate fromDate,
            LocalDate toDate,
            Long doctorId,
            ServiceType serviceType,
            String room
    ) {
        return getAvailableShifts(date, fromDate, toDate, doctorId, serviceType, room, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftResponse> getAvailableShifts(
            LocalDate date,
            LocalDate fromDate,
            LocalDate toDate,
            Long doctorId,
            ServiceType serviceType,
            String room,
            Long facilityId
    ) {
        return getShifts(date, fromDate, toDate, doctorId, serviceType, ShiftStatus.OPEN, room, facilityId).stream()
                .filter(s -> s.getAvailableSlots() > 0)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<DoctorOptionResponse> getAvailableDoctors() {
        List<User> doctors = userRepository.searchUsers("", Role.NHAN_VIEN_Y_TE, UserStatus.ACTIVE);
        return doctors.stream()
                .map(DoctorOptionResponse::fromEntity)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ShiftResponse getShiftById(Long id) {
        Shift shift = shiftRepository.findByIdWithDoctor(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca tư vấn với mã ID: " + id));
        return ShiftResponse.fromEntity(shift);
    }

    @Override
    @Transactional
    public ShiftResponse createShift(ShiftRequest request, String currentUsername) {
        validateTimeRange(request.getStartTime(), request.getEndTime());
        ServiceType effectiveType = resolvePsychologicalServiceType(request.getServiceType());
        int effectiveMaxSlots = resolveMaxSlots(request.getMaxQuantity(), DEFAULT_MAX_SLOTS);

        MedicalStaff staff = resolveAndValidateStaff(request.getDoctorId(), currentUsername, null);
        enforceDoctorShiftOwnership(
                currentUsername,
                staff.getId(),
                "Chuyên gia tâm lý chỉ được phép mở ca tư vấn cho chính mình"
        );

        String cleanRoom = cleanRoomName(request.getRoom());
        ensureNoOverlapForSlot(staff, request.getShiftDate(), request.getStartTime(), request.getEndTime(), cleanRoom, null);

        Shift shift = new Shift(
                staff,
                request.getShiftDate(),
                request.getStartTime(),
                request.getEndTime(),
                effectiveType,
                cleanRoom,
                effectiveMaxSlots
        );

        Shift savedShift = shiftRepository.save(shift);
        return ShiftResponse.fromEntity(savedShift);
    }

    @Override
    @Transactional
    public List<ShiftResponse> createBulkShifts(BulkShiftRequest request, String currentUsername) {
        if (request == null || request.getShiftDate() == null) {
            throw new BadRequestException("Ngày tư vấn không được để trống.");
        }

        List<TimeSlot> targetSlots = resolveBulkTargetSlots(request.getSession(), request.getMode(), request.getSelectedSlots());
        int effectiveMaxSlots = resolveMaxSlots(request.getMaxQuantity(), DEFAULT_MAX_SLOTS);

        MedicalStaff staff = resolveAndValidateStaff(request.getDoctorId(), currentUsername, null);
        enforceDoctorShiftOwnership(
                currentUsername,
                staff.getId(),
                "Chuyên gia tâm lý chỉ được phép mở ca tư vấn cho chính mình"
        );

        String cleanRoom = cleanRoomName(request.getRoom());
        List<Shift> shiftsToSave = new ArrayList<>(targetSlots.size());

        for (TimeSlot slot : targetSlots) {
            ensureNoOverlapForSlot(staff, request.getShiftDate(), slot.startTime(), slot.endTime(), cleanRoom, slot.key());
            shiftsToSave.add(new Shift(
                    staff,
                    request.getShiftDate(),
                    slot.startTime(),
                    slot.endTime(),
                    ServiceType.TU_VAN_TAM_LY,
                    cleanRoom,
                    effectiveMaxSlots
            ));
        }

        List<Shift> savedShifts = shiftRepository.saveAll(shiftsToSave);
        List<Shift> effectiveSaved = savedShifts != null ? savedShifts : shiftsToSave;
        return effectiveSaved.stream()
                .map(ShiftResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional
    public ShiftResponse updateShift(Long id, ShiftRequest request, String currentUsername) {
        Shift shift = shiftRepository.findByIdWithDoctor(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca tư vấn với mã ID: " + id));

        Long existingStaffId = shift.getStaff() != null ? shift.getStaff().getId() : null;
        enforceDoctorShiftOwnership(
                currentUsername,
                existingStaffId,
                "Chuyên gia tâm lý chỉ được phép chỉnh sửa ca tư vấn do chính mình phụ trách"
        );

        validateTimeRange(request.getStartTime(), request.getEndTime());
        ServiceType effectiveType = resolvePsychologicalServiceType(request.getServiceType());

        MedicalStaff staff = resolveAndValidateStaff(request.getDoctorId(), currentUsername, shift.getStaff());
        enforceDoctorShiftOwnership(
                currentUsername,
                staff.getId(),
                "Chuyên gia tâm lý không được phép chuyển ca tư vấn sang cho chuyên gia khác"
        );

        int bookedQty = shift.getBookedSlots() != null ? shift.getBookedSlots() : 0;
        int fallbackMax = shift.getMaxSlots() != null ? shift.getMaxSlots() : DEFAULT_MAX_SLOTS;
        int effectiveMaxSlots = resolveMaxSlots(request.getMaxQuantity(), fallbackMax);

        if (effectiveMaxSlots < bookedQty) {
            throw new BadRequestException(
                    "Không thể giảm số lượng tối đa (" + effectiveMaxSlots +
                    ") thấp hơn số lịch hẹn đã đặt (" + bookedQty + ")."
            );
        }

        if (request.getStatus() == ShiftStatus.ENDED && bookedQty > 0) {
            throw new BadRequestException(
                    "Ca tư vấn đã có " + bookedQty + " lịch hẹn. Vui lòng hủy hoặc dời tất cả lịch hẹn trước khi hủy ca."
            );
        }

        ShiftStatus nextStatus;
        if (request.getStatus() == ShiftStatus.ENDED) {
            nextStatus = ShiftStatus.ENDED;
        } else {
            nextStatus = bookedQty >= effectiveMaxSlots ? ShiftStatus.FULL : ShiftStatus.OPEN;
        }

        String cleanRoom = cleanRoomName(request.getRoom());

        if (nextStatus != ShiftStatus.ENDED) {
            boolean overlapping = shiftRepository.existsOverlappingShiftExcludingId(
                    id,
                    staff.getId(),
                    request.getShiftDate(),
                    request.getStartTime(),
                    request.getEndTime()
            );
            if (overlapping) {
                String doctorName = staff.getUser() != null ? staff.getUser().getFullName() : "này";
                throw new DuplicateResourceException(
                        "Chuyên gia tâm lý " + doctorName + " đã có ca tư vấn trùng khung giờ trong ngày " + request.getShiftDate() + "."
                );
            }

            if (cleanRoom != null) {
                boolean roomOverlapping = shiftRepository.existsOverlappingRoomExcludingId(
                        id,
                        cleanRoom,
                        request.getShiftDate(),
                        request.getStartTime(),
                        request.getEndTime()
                );
                if (roomOverlapping) {
                    throw new DuplicateResourceException(
                            "Phòng tư vấn '" + cleanRoom + "' đã có ca trùng khung giờ trong ngày " + request.getShiftDate() + "."
                    );
                }
            }
        }

        shift.setStaff(staff);
        shift.setShiftDate(request.getShiftDate());
        shift.setStartTime(request.getStartTime());
        shift.setEndTime(request.getEndTime());
        shift.setShiftType(effectiveType);
        shift.setRoom(cleanRoom);
        shift.setMaxSlots(effectiveMaxSlots);
        shift.setStatus(nextStatus);

        Shift updatedShift = shiftRepository.save(shift);
        return ShiftResponse.fromEntity(updatedShift);
    }

    @Override
    @Transactional
    public void deleteShift(Long id, String currentUsername) {
        Shift shift = shiftRepository.findByIdWithDoctor(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca tư vấn với mã ID: " + id));

        Long existingStaffId = shift.getStaff() != null ? shift.getStaff().getId() : null;
        enforceDoctorShiftOwnership(
                currentUsername,
                existingStaffId,
                "Chuyên gia tâm lý chỉ được phép xóa ca tư vấn do chính mình phụ trách"
        );

        int bookedQty = shift.getBookedSlots() != null ? shift.getBookedSlots() : 0;
        if (bookedQty > 0) {
            throw new BadRequestException(
                    "Ca tư vấn đã có " + bookedQty + " lịch hẹn. Vui lòng hủy hoặc dời tất cả lịch hẹn trước khi xóa ca."
            );
        }

        shiftRepository.delete(shift);
    }

    private void ensureNoOverlapForSlot(
            MedicalStaff staff,
            LocalDate shiftDate,
            LocalTime startTime,
            LocalTime endTime,
            String cleanRoom,
            String slotLabel
    ) {
        boolean overlapping = shiftRepository.existsOverlappingShift(
                staff.getId(),
                shiftDate,
                startTime,
                endTime
        );
        String slotDetail = slotLabel != null ? " (" + slotLabel + ")" : "";
        if (overlapping) {
            String doctorName = staff.getUser() != null ? staff.getUser().getFullName() : "này";
            throw new DuplicateResourceException(
                    "Chuyên gia tâm lý " + doctorName + " đã có ca tư vấn trùng khung giờ" + slotDetail + " trong ngày " + shiftDate + "."
            );
        }

        if (cleanRoom != null) {
            boolean roomOverlapping = shiftRepository.existsOverlappingRoom(
                    cleanRoom,
                    shiftDate,
                    startTime,
                    endTime
            );
            if (roomOverlapping) {
                throw new DuplicateResourceException(
                        "Phòng tư vấn '" + cleanRoom + "' đã có ca trùng khung giờ" + slotDetail + " trong ngày " + shiftDate + "."
                );
            }
        }
    }

    private List<TimeSlot> resolveBulkTargetSlots(String rawSession, String rawMode, List<String> selectedSlots) {
        if (rawSession == null || rawSession.isBlank()) {
            throw new BadRequestException("Buổi tư vấn (session) không được để trống.");
        }
        String normalizedSession = rawSession.trim().toUpperCase(Locale.ROOT);
        List<TimeSlot> sessionSlots;
        if (SESSION_MORNING.equals(normalizedSession)) {
            sessionSlots = MORNING_SLOTS;
        } else if (SESSION_AFTERNOON.equals(normalizedSession)) {
            sessionSlots = AFTERNOON_SLOTS;
        } else {
            throw new BadRequestException("Buổi tư vấn không hợp lệ: " + rawSession + ". Chỉ chấp nhận MORNING hoặc AFTERNOON.");
        }

        String normalizedMode = (rawMode == null || rawMode.isBlank())
                ? MODE_FULL_SESSION
                : rawMode.trim().toUpperCase(Locale.ROOT);

        if (MODE_FULL_SESSION.equals(normalizedMode)) {
            return sessionSlots;
        }
        if (!MODE_CUSTOM_SLOTS.equals(normalizedMode)) {
            throw new BadRequestException("Chế độ mở ca không hợp lệ: " + rawMode + ". Chỉ chấp nhận FULL_SESSION hoặc CUSTOM_SLOTS.");
        }

        if (selectedSlots == null || selectedSlots.isEmpty()) {
            throw new BadRequestException("Vui lòng chọn ít nhất một khung giờ 30 phút khi mở ca lẻ (CUSTOM_SLOTS).");
        }

        Map<String, TimeSlot> allowedByKey = new LinkedHashMap<>();
        for (TimeSlot slot : sessionSlots) {
            allowedByKey.put(slot.key(), slot);
        }

        Map<String, TimeSlot> chosen = new LinkedHashMap<>();
        for (String rawSlot : selectedSlots) {
            String normalizedKey = normalizeSlotKey(rawSlot);
            TimeSlot matched = allowedByKey.get(normalizedKey);
            if (matched == null) {
                throw new BadRequestException(
                        "Khung giờ '" + rawSlot + "' không thuộc danh sách khung 30 phút chuẩn của buổi " + normalizedSession + "."
                );
            }
            chosen.putIfAbsent(matched.key(), matched);
        }

        return chosen.values().stream()
                .sorted(Comparator.comparing(TimeSlot::startTime))
                .toList();
    }

    private String normalizeSlotKey(String rawSlot) {
        if (rawSlot == null || rawSlot.isBlank()) {
            return "";
        }
        String cleaned = rawSlot.trim()
                .replace('–', '-')
                .replace('—', '-')
                .replace(" ", "");
        int dashIdx = cleaned.indexOf('-');
        if (dashIdx <= 0 || dashIdx == cleaned.length() - 1) {
            return cleaned;
        }
        String left = trimSecondsIfPresent(cleaned.substring(0, dashIdx));
        String right = trimSecondsIfPresent(cleaned.substring(dashIdx + 1));
        return left + "-" + right;
    }

    private String trimSecondsIfPresent(String timePart) {
        if (timePart.length() == 8 && timePart.charAt(2) == ':' && timePart.charAt(5) == ':') {
            return timePart.substring(0, 5);
        }
        return timePart;
    }

    private ServiceType resolvePsychologicalServiceType(ServiceType requestedType) {
        if (requestedType == null || requestedType == ServiceType.TU_VAN_TAM_LY) {
            return ServiceType.TU_VAN_TAM_LY;
        }
        throw new BadRequestException("Hệ thống hiện chỉ hỗ trợ mở ca Tư vấn tâm lý (TU_VAN_TAM_LY).");
    }

    private int resolveMaxSlots(Integer requestedMax, int defaultVal) {
        if (requestedMax == null) {
            return defaultVal;
        }
        if (requestedMax < 1) {
            throw new BadRequestException("Số lượng tối đa phải từ 1 sinh viên trở lên.");
        }
        return requestedMax;
    }

    private String cleanRoomName(String rawRoom) {
        return (rawRoom != null && !rawRoom.trim().isEmpty()) ? rawRoom.trim() : null;
    }

    private void enforceDoctorShiftOwnership(String currentUsername, Long targetStaffId, String deniedMessage) {
        if (currentUsername == null || currentUsername.isBlank()) {
            return;
        }
        Optional<User> actorOpt = userRepository.findByUsername(currentUsername.trim());
        if (actorOpt.isPresent() && actorOpt.get().getRole() == Role.NHAN_VIEN_Y_TE) {
            Long actorId = actorOpt.get().getId();
            if (targetStaffId == null || !targetStaffId.equals(actorId)) {
                throw new AccessDeniedException(deniedMessage);
            }
        }
    }

    private void validateTimeRange(LocalTime startTime, LocalTime endTime) {
        if (!endTime.isAfter(startTime)) {
            throw new BadRequestException("Giờ kết thúc phải lớn hơn giờ bắt đầu.");
        }
    }

    private MedicalStaff resolveAndValidateStaff(Long requestedDoctorId, String currentUsername, MedicalStaff fallbackStaff) {
        if (requestedDoctorId == null && fallbackStaff != null) {
            User fallbackDoctor = fallbackStaff.getUser();
            if (fallbackDoctor != null) {
                if (fallbackDoctor.getRole() != Role.NHAN_VIEN_Y_TE) {
                    throw new BadRequestException("Người dùng được chọn không phải là Chuyên gia tâm lý.");
                }
                if (fallbackDoctor.getStatus() != UserStatus.ACTIVE) {
                    throw new BadRequestException("Tài khoản Chuyên gia tâm lý đang bị khóa, không thể phân công ca tư vấn.");
                }
            }
            return fallbackStaff;
        }

        User doctor;
        if (requestedDoctorId != null) {
            doctor = userRepository.findById(requestedDoctorId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Không tìm thấy chuyên gia tâm lý với mã ID: " + requestedDoctorId
                    ));
        } else if (currentUsername != null && !currentUsername.isBlank()) {
            User currentUser = userRepository.findByUsername(currentUsername.trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản đang đăng nhập."));
            if (currentUser.getRole() != Role.NHAN_VIEN_Y_TE) {
                throw new BadRequestException("Chuyên gia tâm lý phụ trách không được để trống.");
            }
            doctor = currentUser;
        } else {
            throw new BadRequestException("Chuyên gia tâm lý phụ trách không được để trống.");
        }

        if (doctor.getRole() != Role.NHAN_VIEN_Y_TE) {
            throw new BadRequestException("Người dùng được chọn không phải là Chuyên gia tâm lý.");
        }
        if (doctor.getStatus() != UserStatus.ACTIVE) {
            throw new BadRequestException("Tài khoản Chuyên gia tâm lý đang bị khóa, không thể phân công ca tư vấn.");
        }

        return medicalStaffRepository.findById(doctor.getId())
                .orElseGet(() -> {
                    MedicalStaff newStaff = MedicalStaff.builder()
                            .user(doctor)
                            .id(doctor.getId())
                            .staffCode("CG" + String.format("%04d", doctor.getId()))
                            .title("CHUYEN_GIA_TAM_LY")
                            .specialty("TAM_LY")
                            .build();
                    return medicalStaffRepository.save(newStaff);
                });
    }

    public record TimeSlot(LocalTime startTime, LocalTime endTime, String key) {
        public static TimeSlot of(int startHour, int startMinute, int endHour, int endMinute) {
            LocalTime start = LocalTime.of(startHour, startMinute);
            LocalTime end = LocalTime.of(endHour, endMinute);
            return new TimeSlot(start, end, start.format(SLOT_TIME_FORMAT) + "-" + end.format(SLOT_TIME_FORMAT));
        }
    }
}
