package com.unicare.presentation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.unicare.application.dto.request.RejectHandbookRequest;
import com.unicare.application.dto.response.HandbookResponse;
import com.unicare.application.service.HandbookService;
import com.unicare.presentation.advice.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.security.Principal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminHandbookControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private HandbookService handbookService;

    private Principal adminPrincipal;

    @BeforeEach
    void setUp() {
        AdminHandbookController adminHandbookController = new AdminHandbookController(handbookService);
        mockMvc = MockMvcBuilders.standaloneSetup(adminHandbookController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        adminPrincipal = () -> "admin01";
    }

    @Test
    @DisplayName("GET /api/admin/handbooks - Lấy danh sách hàng chờ duyệt và chi tiết bài viết thành công")
    void getAllAndDetailHandbooks_Success() throws Exception {
        HandbookResponse item = HandbookResponse.builder()
                .id(1L)
                .title("Cân bằng cảm xúc")
                .topic("EMOTION_BALANCE")
                .status("PENDING")
                .authorId(3L)
                .authorName("ThS. Nguyễn Tâm Lý")
                .build();
        when(handbookService.getAllHandbooksForAdmin(null, null, "PENDING"))
                .thenReturn(List.of(item));

        mockMvc.perform(get("/api/admin/handbooks").param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data[0].authorName").value("ThS. Nguyễn Tâm Lý"));

        when(handbookService.getHandbookByIdForAdmin(1L)).thenReturn(item);
        mockMvc.perform(get("/api/admin/handbooks/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1));
    }

    @Test
    @DisplayName("PATCH /api/admin/handbooks/{id}/approve và /reject - Duyệt & từ chối bài viết thành công")
    void approveAndRejectHandbook_Success() throws Exception {
        HandbookResponse approved = HandbookResponse.builder()
                .id(5L)
                .title("Cân bằng cảm xúc")
                .status("PUBLISHED")
                .publisherId(1L)
                .publisherName("Cán bộ CTSV")
                .publishedAt(OffsetDateTime.now())
                .build();
        when(handbookService.approveHandbook(5L, "admin01")).thenReturn(approved);

        mockMvc.perform(patch("/api/admin/handbooks/5/approve").principal(adminPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.reviewedByName").value("Cán bộ CTSV"));

        HandbookResponse rejected = HandbookResponse.builder()
                .id(5L)
                .status("REJECTED")
                .rejectReason("Thiếu tài liệu tham khảo")
                .build();
        when(handbookService.rejectHandbook(5L, "Thiếu tài liệu tham khảo", "admin01"))
                .thenReturn(rejected);

        mockMvc.perform(patch("/api/admin/handbooks/5/reject")
                        .principal(adminPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                RejectHandbookRequest.builder().rejectReason("Thiếu tài liệu tham khảo").build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.rejectReason").value("Thiếu tài liệu tham khảo"));

        // Thiếu lý do từ chối -> 400 Bad Request
        mockMvc.perform(patch("/api/admin/handbooks/5/reject")
                        .principal(adminPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rejectReason\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/admin/handbooks đã bị gỡ bỏ (405 Method Not Allowed) — Admin không còn tự tạo bài mới")
    void postAdminHandbook_Removed() throws Exception {
        mockMvc.perform(post("/api/admin/handbooks")
                        .principal(adminPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Test\",\"content\":\"Test\",\"topic\":\"RELAXATION\"}"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    @DisplayName("PATCH /status và DELETE /api/admin/handbooks/{id} - Đổi trạng thái hiển thị và xóa thành công")
    void statusAndDeleteHandbook_Success() throws Exception {
        HandbookResponse hidden = HandbookResponse.builder().id(5L).status("HIDDEN").build();
        when(handbookService.updateHandbookStatus(5L, "HIDDEN")).thenReturn(hidden);

        mockMvc.perform(patch("/api/admin/handbooks/5/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "HIDDEN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("HIDDEN"));

        HandbookResponse published = HandbookResponse.builder().id(5L).status("PUBLISHED").build();
        when(handbookService.updateHandbookStatus(5L, "PUBLISHED")).thenReturn(published);

        mockMvc.perform(patch("/api/admin/handbooks/5/status").param("status", "PUBLISHED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));

        mockMvc.perform(delete("/api/admin/handbooks/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        verify(handbookService).deleteHandbook(5L);
    }

    @Test
    @DisplayName("Kiểm tra annotation @PreAuthorize chỉ cho phép BAN_QUAN_LY")
    void controllerRequiresManagerRole() {
        PreAuthorize annotation = AdminHandbookController.class.getAnnotation(PreAuthorize.class);
        assertThat(annotation).isNotNull();
        assertThat(annotation.value()).isEqualTo("hasRole('BAN_QUAN_LY')");
    }
}
