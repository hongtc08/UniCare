package com.unicare.application.service;

import com.unicare.application.dto.request.HandbookRequest;
import com.unicare.application.dto.response.HandbookResponse;
import com.unicare.application.service.impl.HandbookServiceImpl;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.Handbook;
import com.unicare.domain.entity.ManagementStaff;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.UserStatus;
import com.unicare.domain.repository.HandbookRepository;
import com.unicare.domain.repository.ManagementStaffRepository;
import com.unicare.domain.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HandbookServiceImplTest {

    @Mock
    private HandbookRepository handbookRepository;

    @Mock
    private ManagementStaffRepository managementStaffRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private HandbookServiceImpl handbookService;

    private User adminUser;
    private User studentUser;
    private ManagementStaff managementStaff;
    private Handbook publishedHandbook;
    private Handbook hiddenHandbook;

    @BeforeEach
    void setUp() {
        adminUser = new User("admin01", "pwd", "Cán bộ CTSV", Role.BAN_QUAN_LY, UserStatus.ACTIVE);
        adminUser.setId(1L);

        studentUser = new User("24520579", "pwd", "Sinh viên A", Role.SINH_VIEN, UserStatus.ACTIVE);
        studentUser.setId(2L);

        managementStaff = ManagementStaff.builder()
                .id(1L)
                .user(adminUser)
                .staffCode("admin01")
                .build();

        publishedHandbook = Handbook.builder()
                .id(10L)
                .title("Kỹ thuật hít thở 4-7-8 giảm lo âu")
                .content("Hướng dẫn chi tiết cách thực hành hít thở thư giãn...")
                .topic("ANXIETY_COPING")
                .status("PUBLISHED")
                .publishedAt(OffsetDateTime.now())
                .publisher(managementStaff)
                .build();

        hiddenHandbook = Handbook.builder()
                .id(11L)
                .title("Bài nháp cải thiện giấc ngủ")
                .content("Nội dung đang chỉnh sửa...")
                .topic("SLEEP_HYGIENE")
                .status("HIDDEN")
                .publishedAt(OffsetDateTime.now())
                .publisher(managementStaff)
                .build();

        lenient().when(managementStaffRepository.save(any(ManagementStaff.class))).thenAnswer(inv -> {
            ManagementStaff staff = inv.getArgument(0);
            if (staff.getId() == null && staff.getUser() != null) {
                staff.setId(staff.getUser().getId());
            }
            return staff;
        });
        lenient().when(handbookRepository.save(any(Handbook.class))).thenAnswer(inv -> {
            Handbook h = inv.getArgument(0);
            if (h.getId() == null) {
                h.setId(100L);
            }
            return h;
        });
    }

    @Test
    @DisplayName("Public - Lọc bài viết đã xuất bản theo keyword và topic tinh thần")
    void getPublishedHandbooks_Success() {
        when(handbookRepository.searchHandbooks("hít thở", "ANXIETY_COPING", "PUBLISHED"))
                .thenReturn(List.of(publishedHandbook));

        List<HandbookResponse> results = handbookService.getPublishedHandbooks("  hít thở  ", "anxiety_coping");

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getTitle()).contains("4-7-8");
        assertThat(results.get(0).getPublisherName()).isEqualTo("Cán bộ CTSV");
    }

    @Test
    @DisplayName("Public - Không cho xem chi tiết bài viết đang HIDDEN (404)")
    void getPublishedHandbookById_Hidden_ThrowsNotFound() {
        when(handbookRepository.findByIdWithPublisher(11L)).thenReturn(Optional.of(hiddenHandbook));

        assertThatThrownBy(() -> handbookService.getPublishedHandbookById(11L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Public - Xem chi tiết bài PUBLISHED thành công")
    void getPublishedHandbookById_Success() {
        when(handbookRepository.findByIdWithPublisher(10L)).thenReturn(Optional.of(publishedHandbook));

        HandbookResponse response = handbookService.getPublishedHandbookById(10L);

        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getTopic()).isEqualTo("ANXIETY_COPING");
    }

    @Test
    @DisplayName("Admin - Tạo mới bài viết và tự tạo ManagementStaff nếu chưa có bản ghi con")
    void createHandbook_AutoCreatesManagementStaff() {
        HandbookRequest request = HandbookRequest.builder()
                .title("  Quản lý căng thẳng mùa thi  ")
                .content("  Chia nhỏ mục tiêu học tập mỗi ngày...  ")
                .topic("stress_management")
                .build();

        when(userRepository.findByUsername("admin01")).thenReturn(Optional.of(adminUser));
        when(managementStaffRepository.findById(1L)).thenReturn(Optional.empty());

        HandbookResponse response = handbookService.createHandbook(request, "admin01");

        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getTitle()).isEqualTo("Quản lý căng thẳng mùa thi");
        assertThat(response.getTopic()).isEqualTo("STRESS_MANAGEMENT");
        assertThat(response.getStatus()).isEqualTo("PUBLISHED");
        verify(managementStaffRepository).save(any(ManagementStaff.class));
    }

    @Test
    @DisplayName("Admin - Chặn chủ đề cũ đã loại bỏ (FIRST_AID, EPIDEMIC_PREVENTION)")
    void createHandbook_LegacyTopic_ThrowsBadRequest() {
        HandbookRequest firstAidRequest = HandbookRequest.builder()
                .title("Sơ cứu say nắng")
                .content("Nội dung...")
                .topic("FIRST_AID")
                .build();

        when(userRepository.findByUsername("admin01")).thenReturn(Optional.of(adminUser));
        when(managementStaffRepository.findById(1L)).thenReturn(Optional.of(managementStaff));

        assertThatThrownBy(() -> handbookService.createHandbook(firstAidRequest, "admin01"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("FIRST_AID");
    }

    @Test
    @DisplayName("Admin - Chặn tài khoản không phải BAN_QUAN_LY tạo bài viết")
    void createHandbook_NonManager_ThrowsAccessDenied() {
        HandbookRequest request = HandbookRequest.builder()
                .title("Thư giãn")
                .content("Nội dung...")
                .topic("RELAXATION")
                .build();

        when(userRepository.findByUsername("24520579")).thenReturn(Optional.of(studentUser));

        assertThatThrownBy(() -> handbookService.createHandbook(request, "24520579"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Admin - Cập nhật bài viết, đổi trạng thái và xóa thành công")
    void updateAndDeleteHandbook_Success() {
        HandbookRequest updateRequest = HandbookRequest.builder()
                .title("Ngủ ngon hơn mỗi tối")
                .content("Hạn chế màn hình 30 phút trước khi ngủ")
                .topic("SLEEP_HYGIENE")
                .status("PUBLISHED")
                .build();

        when(userRepository.findByUsername("admin01")).thenReturn(Optional.of(adminUser));
        when(managementStaffRepository.findById(1L)).thenReturn(Optional.of(managementStaff));
        when(handbookRepository.findByIdWithPublisher(11L)).thenReturn(Optional.of(hiddenHandbook));

        HandbookResponse updated = handbookService.updateHandbook(11L, updateRequest, "admin01");
        assertThat(updated.getTitle()).isEqualTo("Ngủ ngon hơn mỗi tối");
        assertThat(updated.getStatus()).isEqualTo("PUBLISHED");

        HandbookResponse toggled = handbookService.updateHandbookStatus(11L, "hidden");
        assertThat(toggled.getStatus()).isEqualTo("HIDDEN");

        when(handbookRepository.findById(11L)).thenReturn(Optional.of(hiddenHandbook));
        handbookService.deleteHandbook(11L);
        verify(handbookRepository).delete(eq(hiddenHandbook));
    }

    @Test
    @DisplayName("Admin - Lấy tất cả bài viết kể cả HIDDEN")
    void getAllHandbooksForAdmin_Success() {
        when(handbookRepository.searchHandbooks("", "", "")).thenReturn(List.of(publishedHandbook, hiddenHandbook));

        List<HandbookResponse> all = handbookService.getAllHandbooksForAdmin(null, null, null);
        assertThat(all).hasSize(2);
    }
}
