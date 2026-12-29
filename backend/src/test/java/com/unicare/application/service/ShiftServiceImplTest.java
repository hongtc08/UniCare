package com.unicare.application.service;

import com.unicare.application.dto.request.BulkShiftRequest;
import com.unicare.application.dto.request.ShiftRequest;
import com.unicare.application.dto.response.DoctorOptionResponse;
import com.unicare.application.dto.response.ShiftResponse;
import com.unicare.application.service.impl.ShiftServiceImpl;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShiftServiceImplTest {

    @Mock
    private ShiftRepository shiftRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private MedicalStaffRepository medicalStaffRepository;

    @InjectMocks
    private ShiftServiceImpl shiftService;

    private User sampleDoctor;
    private MedicalStaff sampleStaff;
    private Shift sampleShift;
    private LocalDate sampleDate;

    @BeforeEach
    void setUp() {
        sampleDoctor = new User("cg01", "hashed_pwd", "ThS. Nguyễn Văn Y", Role.NHAN_VIEN_Y_TE, UserStatus.ACTIVE);
        sampleDoctor.setId(10L);

        sampleStaff = MedicalStaff.builder()
                .id(10L)
                .user(sampleDoctor)
                .staffCode("CG0010")
                .title("CHUYEN_GIA_TAM_LY")
                .specialty("TAM_LY")
                .build();
        sampleDoctor.setMedicalStaff(sampleStaff);

        sampleDate = LocalDate.of(2026, 12, 15);

        sampleShift = new Shift(
                sampleStaff,
                sampleDate,
                LocalTime.of(8, 0),
                LocalTime.of(8, 30),
                ServiceType.TU_VAN_TAM_LY,
                "P.102",
                10
        );
        sampleShift.setId(100L);
        sampleShift.setBookedSlots(3);
    }

    @Test
    @DisplayName("Lấy danh sách ca tư vấn và lọc theo các tiêu chí (bao gồm room) thành công")
    void getShifts_Success_WithFilters() {
        when(shiftRepository.searchShiftsWithDoctor(null, null, null, null, null, null, ""))
                .thenReturn(List.of(sampleShift));
        when(shiftRepository.searchShiftsWithDoctor(
                sampleDate, sampleDate.minusDays(1), sampleDate.plusDays(1),
                10L, ServiceType.TU_VAN_TAM_LY, ShiftStatus.OPEN, "P.102"))
                .thenReturn(List.of(sampleShift));
        when(shiftRepository.searchShiftsWithDoctor(
                sampleDate, null, null, 10L, ServiceType.TU_VAN_TAM_LY, null, "P.999"))
                .thenReturn(List.of());
        when(shiftRepository.searchShiftsWithDoctor(
                sampleDate, null, null, 10L, ServiceType.TU_VAN_TAM_LY, null, ""))
                .thenReturn(List.of(sampleShift));
        when(shiftRepository.searchShiftsWithDoctor(
                sampleDate.plusDays(5), null, null, 99L, ServiceType.KHAM_DA_KHOA, ShiftStatus.ENDED, ""))
                .thenReturn(List.of());

        List<ShiftResponse> all = shiftService.getShifts(null, null, null, null, null, null, null);
        assertThat(all).hasSize(1);
        assertThat(all.get(0).getAvailableSlots()).isEqualTo(7);

        List<ShiftResponse> filteredMatch = shiftService.getShifts(
                sampleDate,
                sampleDate.minusDays(1),
                sampleDate.plusDays(1),
                10L,
                ServiceType.TU_VAN_TAM_LY,
                ShiftStatus.OPEN,
                "P.102"
        );
        assertThat(filteredMatch).hasSize(1);

        List<ShiftResponse> filteredRoomMismatch = shiftService.getShifts(
                sampleDate, null, null, 10L, ServiceType.TU_VAN_TAM_LY, null, "P.999"
        );
        assertThat(filteredRoomMismatch).isEmpty();

        List<ShiftResponse> filteredRoomAll = shiftService.getShifts(
                sampleDate, null, null, 10L, ServiceType.TU_VAN_TAM_LY, null, "ALL"
        );
        assertThat(filteredRoomAll).hasSize(1);

        List<ShiftResponse> filteredOtherFilters = shiftService.getShifts(
                sampleDate.plusDays(5), null, null, 99L, ServiceType.KHAM_DA_KHOA, ShiftStatus.ENDED, null
        );
        assertThat(filteredOtherFilters).isEmpty();
    }

    @Test
    @DisplayName("Lấy danh sách ca tư vấn còn chỗ (GET /api/shifts/available) thành công")
    void getAvailableShifts_Success() {
        Shift fullShift = new Shift(
                sampleStaff, sampleDate, LocalTime.of(10, 0), LocalTime.of(10, 30), ServiceType.TU_VAN_TAM_LY, "P.102", 1
        );
        fullShift.setId(101L);
        fullShift.setBookedSlots(1);
        fullShift.setStatus(ShiftStatus.OPEN);

        when(shiftRepository.searchShiftsWithDoctor(
                sampleDate, null, null, null, ServiceType.TU_VAN_TAM_LY, ShiftStatus.OPEN, ""))
                .thenReturn(List.of(sampleShift, fullShift));
        when(shiftRepository.searchShiftsWithDoctor(
                sampleDate, null, null, 10L, ServiceType.TU_VAN_TAM_LY, ShiftStatus.OPEN, "P.102"))
                .thenReturn(List.of(sampleShift, fullShift));

        List<ShiftResponse> available = shiftService.getAvailableShifts(sampleDate, ServiceType.TU_VAN_TAM_LY);
        assertThat(available).hasSize(1);
        assertThat(available.get(0).getId()).isEqualTo(100L);
        assertThat(available.get(0).getAvailableSlots()).isEqualTo(7);

        List<ShiftResponse> availableNoFacility = shiftService.getAvailableShifts(
                sampleDate, null, null, 10L, ServiceType.TU_VAN_TAM_LY, "P.102"
        );
        assertThat(availableNoFacility).hasSize(1);
    }

    @Test
    @DisplayName("Lấy danh sách chuyên gia tâm lý đang hoạt động cho Dropdown thành công kèm title và specialty")
    void getAvailableDoctors_Success() {
        User doctorWithoutProfile = new User("cg02", "pwd", "ThS. Trần Tâm", Role.NHAN_VIEN_Y_TE, UserStatus.ACTIVE);
        doctorWithoutProfile.setId(11L);

        when(userRepository.searchUsers("", Role.NHAN_VIEN_Y_TE, UserStatus.ACTIVE))
                .thenReturn(List.of(sampleDoctor, doctorWithoutProfile));

        List<DoctorOptionResponse> doctors = shiftService.getAvailableDoctors();

        assertThat(doctors).hasSize(2);
        assertThat(doctors.get(0).getId()).isEqualTo(10L);
        assertThat(doctors.get(0).getName()).isEqualTo("ThS. Nguyễn Văn Y");
        assertThat(doctors.get(0).getTitle()).isEqualTo("CHUYEN_GIA_TAM_LY");
        assertThat(doctors.get(0).getSpecialty()).isEqualTo("TAM_LY");
        assertThat(doctors.get(1).getTitle()).isNull();
        assertThat(doctors.get(1).getSpecialty()).isNull();
        assertThat(DoctorOptionResponse.fromEntity(null)).isNull();

        DoctorOptionResponse legacyOption = new DoctorOptionResponse(
                12L, "cg03", "ThS. C", "ThS. C", Role.NHAN_VIEN_Y_TE, UserStatus.ACTIVE
        );
        DoctorOptionResponse emptyOption = new DoctorOptionResponse();
        emptyOption.setId(legacyOption.getId());
        emptyOption.setUsername(legacyOption.getUsername());
        emptyOption.setName(legacyOption.getName());
        emptyOption.setFullName(legacyOption.getFullName());
        emptyOption.setRole(legacyOption.getRole());
        emptyOption.setStatus(legacyOption.getStatus());
        emptyOption.setTitle("CHUYEN_GIA_TAM_LY");
        emptyOption.setSpecialty("TAM_LY");
        assertThat(emptyOption.getUsername()).isEqualTo("cg03");
        assertThat(emptyOption.getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    @DisplayName("Lọc ca tư vấn với ngày kết thúc nhỏ hơn ngày bắt đầu ném lỗi 400 và getShiftById")
    void getShifts_InvalidDateRange_And_GetById() {
        LocalDate from = LocalDate.of(2026, 12, 30);
        LocalDate to = LocalDate.of(2026, 12, 25);

        assertThatThrownBy(() -> shiftService.getShifts(null, from, to, null, null, null, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Ngày kết thúc tìm kiếm không được nhỏ hơn ngày bắt đầu");

        when(shiftRepository.findByIdWithDoctor(100L)).thenReturn(Optional.of(sampleShift));
        when(shiftRepository.findByIdWithDoctor(999L)).thenReturn(Optional.empty());

        ShiftResponse response = shiftService.getShiftById(100L);
        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getDoctorName()).isEqualTo("ThS. Nguyễn Văn Y");

        assertThatThrownBy(() -> shiftService.getShiftById(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Tạo ca tư vấn đơn lẻ: tự gán mặc định TU_VAN_TAM_LY & maxQuantity = 1 khi không truyền, chặn KHAM_DA_KHOA")
    void createShift_DefaultsToPsychologyAndMaxSlotsOne_And_RejectsGeneral() {
        ShiftRequest defaultReq = new ShiftRequest(
                10L,
                sampleDate,
                LocalTime.of(9, 0),
                LocalTime.of(9, 30),
                null,
                "  Phòng Tư vấn 2  ",
                null
        );

        when(userRepository.findById(10L)).thenReturn(Optional.of(sampleDoctor));
        when(medicalStaffRepository.findById(10L)).thenReturn(Optional.of(sampleStaff));
        when(shiftRepository.existsOverlappingShift(10L, sampleDate, LocalTime.of(9, 0), LocalTime.of(9, 30)))
                .thenReturn(false);
        when(shiftRepository.existsOverlappingRoom("Phòng Tư vấn 2", sampleDate, LocalTime.of(9, 0), LocalTime.of(9, 30)))
                .thenReturn(false);
        when(shiftRepository.save(any(Shift.class))).thenAnswer(inv -> {
            Shift s = inv.getArgument(0);
            s.setId(101L);
            return s;
        });

        ShiftResponse response = shiftService.createShift(defaultReq, "admin01");

        assertThat(response.getId()).isEqualTo(101L);
        assertThat(response.getRoom()).isEqualTo("Phòng Tư vấn 2");
        assertThat(response.getServiceType()).isEqualTo(ServiceType.TU_VAN_TAM_LY);
        assertThat(response.getMaxQuantity()).isEqualTo(1);
        assertThat(response.getBookedSlots()).isZero();
        assertThat(response.getStatus()).isEqualTo(ShiftStatus.OPEN);

        // Chặn KHAM_DA_KHOA và maxQuantity < 1
        ShiftRequest generalReq = new ShiftRequest(
                10L, sampleDate, LocalTime.of(9, 0), LocalTime.of(9, 30), ServiceType.KHAM_DA_KHOA, null, 1
        );
        assertThatThrownBy(() -> shiftService.createShift(generalReq, "admin01"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("TU_VAN_TAM_LY");

        ShiftRequest zeroMaxReq = new ShiftRequest(
                10L, sampleDate, LocalTime.of(9, 0), LocalTime.of(9, 30), ServiceType.TU_VAN_TAM_LY, null, 0
        );
        assertThatThrownBy(() -> shiftService.createShift(zeroMaxReq, "admin01"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("từ 1 sinh viên trở lên");
    }

    @Test
    @DisplayName("POST /api/shifts/bulk: Mở trọn buổi Sáng (FULL_SESSION - 8 khung 30p) và mở lẻ buổi Chiều (CUSTOM_SLOTS)")
    @SuppressWarnings("unchecked")
    void createBulkShifts_FullSessionAndCustomSlots_Success() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(sampleDoctor));
        when(medicalStaffRepository.findById(10L)).thenReturn(Optional.of(sampleStaff));
        when(shiftRepository.existsOverlappingShift(eq(10L), eq(sampleDate), any(), any())).thenReturn(false);
        when(shiftRepository.existsOverlappingRoom(eq("P.102"), eq(sampleDate), any(), any())).thenReturn(false);
        when(shiftRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        // 1. FULL_SESSION (và mode == null mặc định FULL_SESSION): 8 khung Sáng 07:30 -> 11:30
        BulkShiftRequest morningFull = new BulkShiftRequest(
                10L, sampleDate, "morning", null, null, " P.102 ", null
        );
        List<ShiftResponse> morningCreated = shiftService.createBulkShifts(morningFull, "admin01");
        assertThat(morningCreated).hasSize(8);
        assertThat(morningCreated.get(0).getStartTime()).isEqualTo(LocalTime.of(7, 30));
        assertThat(morningCreated.get(0).getEndTime()).isEqualTo(LocalTime.of(8, 0));
        assertThat(morningCreated.get(7).getStartTime()).isEqualTo(LocalTime.of(11, 0));
        assertThat(morningCreated.get(7).getEndTime()).isEqualTo(LocalTime.of(11, 30));
        assertThat(morningCreated.get(0).getMaxQuantity()).isEqualTo(1);
        assertThat(morningCreated.get(0).getServiceType()).isEqualTo(ServiceType.TU_VAN_TAM_LY);

        // 2. CUSTOM_SLOTS buổi Chiều: khử trùng lặp, chuẩn hóa dấu gạch/giây và sắp xếp tăng dần; room = null không check trùng phòng
        BulkShiftRequest afternoonCustom = new BulkShiftRequest(
                10L,
                sampleDate,
                "AFTERNOON",
                "CUSTOM_SLOTS",
                List.of("15:00 – 15:30", "13:00:00-13:30:00", "15:00-15:30"),
                "   ",
                2
        );
        List<ShiftResponse> afternoonCreated = shiftService.createBulkShifts(afternoonCustom, "admin01");
        assertThat(afternoonCreated).hasSize(2);
        assertThat(afternoonCreated.get(0).getStartTime()).isEqualTo(LocalTime.of(13, 0));
        assertThat(afternoonCreated.get(0).getEndTime()).isEqualTo(LocalTime.of(13, 30));
        assertThat(afternoonCreated.get(1).getStartTime()).isEqualTo(LocalTime.of(15, 0));
        assertThat(afternoonCreated.get(1).getRoom()).isNull();
        assertThat(afternoonCreated.get(1).getMaxQuantity()).isEqualTo(2);
        verify(shiftRepository, never()).existsOverlappingRoom(eq(null), any(), any(), any());
    }

    @Test
    @DisplayName("POST /api/shifts/bulk: Validate các lỗi tham số, quyền sở hữu và trùng giờ chuyên gia/phòng")
    void createBulkShifts_ValidationOwnershipAndOverlapErrors() {
        assertThatThrownBy(() -> shiftService.createBulkShifts(null, "admin01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> shiftService.createBulkShifts(new BulkShiftRequest(10L, null, "MORNING", null, null, null, 1), "admin01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> shiftService.createBulkShifts(new BulkShiftRequest(10L, sampleDate, "  ", null, null, null, 1), "admin01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> shiftService.createBulkShifts(new BulkShiftRequest(10L, sampleDate, "EVENING", null, null, null, 1), "admin01"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("MORNING hoặc AFTERNOON");
        assertThatThrownBy(() -> shiftService.createBulkShifts(new BulkShiftRequest(10L, sampleDate, "MORNING", "INVALID_MODE", null, null, 1), "admin01"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("FULL_SESSION hoặc CUSTOM_SLOTS");
        assertThatThrownBy(() -> shiftService.createBulkShifts(new BulkShiftRequest(10L, sampleDate, "MORNING", "CUSTOM_SLOTS", List.of(), null, 1), "admin01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> shiftService.createBulkShifts(new BulkShiftRequest(10L, sampleDate, "MORNING", "CUSTOM_SLOTS", List.of("13:00-13:30"), null, 1), "admin01"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("không thuộc danh sách khung 30 phút chuẩn");
        assertThatThrownBy(() -> shiftService.createBulkShifts(new BulkShiftRequest(10L, sampleDate, "MORNING", "CUSTOM_SLOTS", List.of("   "), null, 1), "admin01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> shiftService.createBulkShifts(new BulkShiftRequest(10L, sampleDate, "MORNING", "CUSTOM_SLOTS", List.of("08:00"), null, 1), "admin01"))
                .isInstanceOf(BadRequestException.class);

        // Chuyên gia cg01 cố mở ca bulk cho chuyên gia khác (id = 20L) -> 403 Forbidden
        User otherDoctor = new User("cg02", "pwd", "ThS. Khác", Role.NHAN_VIEN_Y_TE, UserStatus.ACTIVE);
        otherDoctor.setId(20L);
        MedicalStaff otherStaff = MedicalStaff.builder().id(20L).user(otherDoctor).staffCode("CG0020").title("CHUYEN_GIA_TAM_LY").specialty("TAM_LY").build();
        when(userRepository.findById(20L)).thenReturn(Optional.of(otherDoctor));
        when(medicalStaffRepository.findById(20L)).thenReturn(Optional.of(otherStaff));
        when(userRepository.findByUsername("cg01")).thenReturn(Optional.of(sampleDoctor));

        BulkShiftRequest bulkForOther = new BulkShiftRequest(20L, sampleDate, "MORNING", "CUSTOM_SLOTS", List.of("07:30-08:00"), null, 1);
        assertThatThrownBy(() -> shiftService.createBulkShifts(bulkForOther, "cg01"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("chỉ được phép mở ca tư vấn cho chính mình");

        // Trùng giờ chuyên gia ở khung 08:00-08:30 -> ném 409 kèm khung giờ cụ thể
        when(userRepository.findById(10L)).thenReturn(Optional.of(sampleDoctor));
        when(medicalStaffRepository.findById(10L)).thenReturn(Optional.of(sampleStaff));
        when(shiftRepository.existsOverlappingShift(10L, sampleDate, LocalTime.of(7, 30), LocalTime.of(8, 0))).thenReturn(false);
        when(shiftRepository.existsOverlappingShift(10L, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30))).thenReturn(true);

        BulkShiftRequest overlapDocBulk = new BulkShiftRequest(10L, sampleDate, "MORNING", "FULL_SESSION", null, null, 1);
        assertThatThrownBy(() -> shiftService.createBulkShifts(overlapDocBulk, "admin01"))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("08:00-08:30");

        // Trùng phòng tư vấn -> ném 409 kèm khung giờ cụ thể
        when(shiftRepository.existsOverlappingShift(10L, sampleDate, LocalTime.of(7, 30), LocalTime.of(8, 0))).thenReturn(false);
        when(shiftRepository.existsOverlappingRoom("P.102", sampleDate, LocalTime.of(7, 30), LocalTime.of(8, 0))).thenReturn(true);

        BulkShiftRequest overlapRoomBulk = new BulkShiftRequest(
                10L, sampleDate, "MORNING", "CUSTOM_SLOTS", List.of("07:30-08:00"), "P.102", 1
        );
        assertThatThrownBy(() -> shiftService.createBulkShifts(overlapRoomBulk, "admin01"))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("P.102")
                .hasMessageContaining("đã được chuyên gia khác đặt")
                .hasMessageContaining("07:30-08:00");
    }

    @Test
    @DisplayName("Tự động gán chuyên gia đang đăng nhập nếu doctorId để trống và kiểm tra các lỗi giờ/trùng/role")
    void createShift_AutoResolve_TimeRange_Overlaps_And_InvalidDoctor() {
        ShiftRequest autoReq = new ShiftRequest(
                null, sampleDate, LocalTime.of(14, 0), LocalTime.of(14, 30), ServiceType.TU_VAN_TAM_LY, null, 1
        );
        when(userRepository.findByUsername("cg01")).thenReturn(Optional.of(sampleDoctor));
        when(medicalStaffRepository.findById(10L)).thenReturn(Optional.of(sampleStaff));
        when(shiftRepository.existsOverlappingShift(10L, sampleDate, LocalTime.of(14, 0), LocalTime.of(14, 30)))
                .thenReturn(false);
        when(shiftRepository.save(any(Shift.class))).thenAnswer(inv -> inv.getArgument(0));

        ShiftResponse autoResp = shiftService.createShift(autoReq, "cg01");
        assertThat(autoResp.getDoctorId()).isEqualTo(10L);

        // Giờ kết thúc <= Giờ bắt đầu
        ShiftRequest badTime = new ShiftRequest(
                10L, sampleDate, LocalTime.of(9, 0), LocalTime.of(8, 30), ServiceType.TU_VAN_TAM_LY, null, 1
        );
        assertThatThrownBy(() -> shiftService.createShift(badTime, "admin01"))
                .isInstanceOf(BadRequestException.class);

        // Trùng ca chuyên gia & trùng phòng khi tạo lẻ và khi cập nhật
        ShiftRequest createOverlap = new ShiftRequest(
                10L, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30), ServiceType.TU_VAN_TAM_LY, "P.102", 1
        );
        when(userRepository.findById(10L)).thenReturn(Optional.of(sampleDoctor));
        when(shiftRepository.existsOverlappingShift(10L, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30)))
                .thenReturn(true);
        assertThatThrownBy(() -> shiftService.createShift(createOverlap, "admin01"))
                .isInstanceOf(DuplicateResourceException.class);

        when(shiftRepository.existsOverlappingShift(10L, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30)))
                .thenReturn(false);
        when(shiftRepository.existsOverlappingRoom("P.102", sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30)))
                .thenReturn(true);
        assertThatThrownBy(() -> shiftService.createShift(createOverlap, "admin01"))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("đã được chuyên gia khác đặt");

        sampleShift.setBookedSlots(0);
        when(shiftRepository.findByIdWithDoctor(100L)).thenReturn(Optional.of(sampleShift));
        when(shiftRepository.existsOverlappingShiftExcludingId(100L, 10L, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30)))
                .thenReturn(true);
        assertThatThrownBy(() -> shiftService.updateShift(100L, createOverlap, "admin01"))
                .isInstanceOf(DuplicateResourceException.class);

        when(shiftRepository.existsOverlappingShiftExcludingId(100L, 10L, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30)))
                .thenReturn(false);
        when(shiftRepository.existsOverlappingRoomExcludingId(100L, "P.102", sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30)))
                .thenReturn(true);
        assertThatThrownBy(() -> shiftService.updateShift(100L, createOverlap, "admin01"))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("đã được chuyên gia khác đặt");

        // Chặn gán cho SV, tài khoản bị khóa, hoặc thiếu doctorId khi Admin gọi
        User studentUser = new User("sv01", "pwd", "Sinh Viên A", Role.SINH_VIEN, UserStatus.ACTIVE);
        studentUser.setId(20L);
        User lockedDoctor = new User("cg_lock", "pwd", "Chuyên gia Khóa", Role.NHAN_VIEN_Y_TE, UserStatus.LOCKED);
        lockedDoctor.setId(30L);
        User adminUser = new User("admin01", "pwd", "Admin", Role.BAN_QUAN_LY, UserStatus.ACTIVE);

        when(userRepository.findById(20L)).thenReturn(Optional.of(studentUser));
        when(userRepository.findById(30L)).thenReturn(Optional.of(lockedDoctor));
        when(userRepository.findByUsername("admin01")).thenReturn(Optional.of(adminUser));

        assertThatThrownBy(() -> shiftService.createShift(
                new ShiftRequest(20L, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30), null, null, 1), "admin01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> shiftService.createShift(
                new ShiftRequest(30L, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30), null, null, 1), "admin01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> shiftService.createShift(
                new ShiftRequest(null, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30), null, null, 1), "admin01"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> shiftService.createShift(
                new ShiftRequest(null, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30), null, null, 1), null))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Cập nhật ca tư vấn: tự chuyển FULL, chặn giảm maxSlots < bookedSlots, hủy ca và khởi tạo MedicalStaff chuẩn CHUYEN_GIA_TAM_LY")
    void updateShift_And_AutoProvisionPsychologistProfile() {
        // 1. Tự động khởi tạo MedicalStaff với CHUYEN_GIA_TAM_LY & TAM_LY
        ShiftRequest provisionReq = new ShiftRequest(
                10L, sampleDate, LocalTime.of(10, 0), LocalTime.of(10, 30), null, null, 1
        );
        when(userRepository.findById(10L)).thenReturn(Optional.of(sampleDoctor));
        when(medicalStaffRepository.findById(10L)).thenReturn(Optional.empty());
        when(medicalStaffRepository.save(any(MedicalStaff.class))).thenAnswer(inv -> inv.getArgument(0));
        when(shiftRepository.existsOverlappingShift(10L, sampleDate, LocalTime.of(10, 0), LocalTime.of(10, 30)))
                .thenReturn(false);
        when(shiftRepository.save(any(Shift.class))).thenAnswer(inv -> inv.getArgument(0));

        shiftService.createShift(provisionReq, "admin01");
        ArgumentCaptor<MedicalStaff> staffCaptor = ArgumentCaptor.forClass(MedicalStaff.class);
        verify(medicalStaffRepository).save(staffCaptor.capture());
        assertThat(staffCaptor.getValue().getTitle()).isEqualTo("CHUYEN_GIA_TAM_LY");
        assertThat(staffCaptor.getValue().getSpecialty()).isEqualTo("TAM_LY");

        // 2. Cập nhật chuyển sang FULL khi maxQuantity == bookedSlots (3)
        when(medicalStaffRepository.findById(10L)).thenReturn(Optional.of(sampleStaff));
        when(shiftRepository.findByIdWithDoctor(100L)).thenReturn(Optional.of(sampleShift));
        when(shiftRepository.existsOverlappingShiftExcludingId(100L, 10L, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30)))
                .thenReturn(false);
        when(shiftRepository.existsOverlappingRoomExcludingId(100L, "P.103", sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30)))
                .thenReturn(false);

        ShiftRequest toFullReq = new ShiftRequest(
                null, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30), null, "P.103", 3
        );
        ShiftResponse fullResp = shiftService.updateShift(100L, toFullReq, "cg01");
        assertThat(fullResp.getStatus()).isEqualTo(ShiftStatus.FULL);

        // 3. Chặn giảm maxQuantity < bookedSlots & chặn ENDED khi đã có lịch hẹn
        ShiftRequest tooSmallReq = new ShiftRequest(
                10L, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30), null, "P.102", 2
        );
        assertThatThrownBy(() -> shiftService.updateShift(100L, tooSmallReq, "admin01"))
                .isInstanceOf(BadRequestException.class);

        ShiftRequest endBookedReq = new ShiftRequest(
                10L, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30), null, "P.102", 10
        );
        endBookedReq.setStatus(ShiftStatus.ENDED);
        assertThatThrownBy(() -> shiftService.updateShift(100L, endBookedReq, "admin01"))
                .isInstanceOf(BadRequestException.class);

        // 4. Hủy ca thành công khi bookedSlots = 0 (và giữ fallback maxSlots khi request.maxQuantity == null)
        sampleShift.setBookedSlots(0);
        ShiftRequest endUnbookedReq = new ShiftRequest(
                10L, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30), null, "   ", null
        );
        endUnbookedReq.setStatus(ShiftStatus.ENDED);
        ShiftResponse endedResp = shiftService.updateShift(100L, endUnbookedReq, "admin01");
        assertThat(endedResp.getStatus()).isEqualTo(ShiftStatus.ENDED);
        assertThat(endedResp.getRoom()).isNull();

        // 5. Fallback doctor có role sai hoặc bị khóa
        User invalidRoleUser = new User("other", "pwd", "Other", Role.SINH_VIEN, UserStatus.ACTIVE);
        sampleShift.setStaff(MedicalStaff.builder().id(50L).user(invalidRoleUser).build());
        assertThatThrownBy(() -> shiftService.updateShift(
                100L, new ShiftRequest(null, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30), null, null, 1), "admin01"))
                .isInstanceOf(BadRequestException.class);

        User lockedFallback = new User("locked", "pwd", "Locked", Role.NHAN_VIEN_Y_TE, UserStatus.LOCKED);
        sampleShift.setStaff(MedicalStaff.builder().id(51L).user(lockedFallback).build());
        assertThatThrownBy(() -> shiftService.updateShift(
                100L, new ShiftRequest(null, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30), null, null, 1), "admin01"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Kiểm tra quyền sở hữu ca tư vấn, xóa ca khám và lọc theo facilityId")
    void shiftOwnership_DeleteShift_And_Facilities() {
        assertThat(shiftService.getFacilities()).hasSize(1);
        when(shiftRepository.searchShiftsWithDoctor(null, null, null, null, null, null, ""))
                .thenReturn(List.of(sampleShift));
        when(shiftRepository.searchShiftsWithDoctor(null, null, null, null, null, ShiftStatus.OPEN, ""))
                .thenReturn(List.of(sampleShift));
        assertThat(shiftService.getShifts(null, null, null, null, null, null, null, 1L)).hasSize(1);
        assertThat(shiftService.getShifts(null, null, null, null, null, null, null, 99L)).isEmpty();
        assertThat(shiftService.getAvailableShifts(null, null, null, null, null, null, 1L)).hasSize(1);

        User otherDoctor = new User("cg02", "pwd", "ThS. Khác", Role.NHAN_VIEN_Y_TE, UserStatus.ACTIVE);
        otherDoctor.setId(20L);
        MedicalStaff otherStaff = MedicalStaff.builder().id(20L).user(otherDoctor).staffCode("CG0020").title("CHUYEN_GIA_TAM_LY").specialty("TAM_LY").build();

        when(userRepository.findByUsername("cg01")).thenReturn(Optional.of(sampleDoctor));
        when(userRepository.findByUsername("cg02")).thenReturn(Optional.of(otherDoctor));
        when(userRepository.findById(20L)).thenReturn(Optional.of(otherDoctor));
        when(medicalStaffRepository.findById(20L)).thenReturn(Optional.of(otherStaff));
        when(shiftRepository.findByIdWithDoctor(100L)).thenReturn(Optional.of(sampleShift));

        ShiftRequest forOther = new ShiftRequest(20L, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30), null, "P2", 1);
        assertThatThrownBy(() -> shiftService.createShift(forOther, "cg01"))
                .isInstanceOf(AccessDeniedException.class);

        ShiftRequest selfUpdate = new ShiftRequest(null, sampleDate, LocalTime.of(8, 0), LocalTime.of(8, 30), null, "P1", 5);
        assertThatThrownBy(() -> shiftService.updateShift(100L, selfUpdate, "cg02"))
                .isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() -> shiftService.updateShift(100L, forOther, "cg01"))
                .isInstanceOf(AccessDeniedException.class);

        // Xóa khi còn lịch hẹn -> 400
        assertThatThrownBy(() -> shiftService.deleteShift(100L))
                .isInstanceOf(BadRequestException.class);

        // Chuyên gia khác xóa -> 403
        sampleShift.setBookedSlots(0);
        assertThatThrownBy(() -> shiftService.deleteShift(100L, "cg02"))
                .isInstanceOf(AccessDeniedException.class);

        // Chính chủ xóa khi chưa có lịch hẹn -> Thành công
        shiftService.deleteShift(100L, "cg01");
        verify(shiftRepository).delete(sampleShift);
    }
}
