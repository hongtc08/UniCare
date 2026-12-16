package com.unicare.presentation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.unicare.application.dto.request.HandbookRequest;
import com.unicare.application.dto.response.HandbookResponse;
import com.unicare.application.dto.response.UploadedImageResponse;
import com.unicare.application.service.HandbookService;
import com.unicare.application.service.ImageStorageService;
import com.unicare.presentation.advice.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;

import java.security.Principal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminHandbookControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private HandbookService handbookService;

    @Mock
    private ImageStorageService imageStorageService;

    private AdminHandbookController adminHandbookController;

    private Principal adminPrincipal;

    @BeforeEach
    void setUp() {
        adminHandbookController = new AdminHandbookController(
                handbookService, imageStorageService, "unicare/handbooks");
        mockMvc = MockMvcBuilders.standaloneSetup(adminHandbookController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        adminPrincipal = () -> "admin01";
    }

    @Test
    @DisplayName("GET /api/admin/handbooks - Lấy danh sách quản trị thành công (200 OK)")
    void getAllHandbooks_Success() throws Exception {
        HandbookResponse item = HandbookResponse.builder()
                .id(1L)
                .title("Cân bằng cảm xúc")
                .topic("EMOTION_BALANCE")
                .status("HIDDEN")
                .publishedAt(OffsetDateTime.now())
                .build();
        when(handbookService.getAllHandbooksForAdmin(null, null, "HIDDEN"))
                .thenReturn(List.of(item));

        mockMvc.perform(get("/api/admin/handbooks").param("status", "HIDDEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].status").value("HIDDEN"));

        when(handbookService.getHandbookByIdForAdmin(1L)).thenReturn(item);
        mockMvc.perform(get("/api/admin/handbooks/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1));
    }

    @Test
    @DisplayName("POST /api/admin/handbooks - Tạo bài viết cẩm nang mới (201 Created)")
    void createHandbook_Success() throws Exception {
        HandbookRequest request = HandbookRequest.builder()
                .title("Cân bằng cảm xúc")
                .content("Nội dung bài viết...")
                .topic("EMOTION_BALANCE")
                .build();

        HandbookResponse response = HandbookResponse.builder()
                .id(5L)
                .title("Cân bằng cảm xúc")
                .content("Nội dung bài viết...")
                .topic("EMOTION_BALANCE")
                .status("PUBLISHED")
                .build();

        when(handbookService.createHandbook(any(HandbookRequest.class), eq("admin01")))
                .thenReturn(response);

        mockMvc.perform(post("/api/admin/handbooks")
                        .principal(adminPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(5));
    }

    @Test
    @DisplayName("PUT / PATCH / DELETE /api/admin/handbooks/{id} - Cập nhật, đổi trạng thái và xóa thành công")
    void updatePatchDeleteHandbook_Success() throws Exception {
        HandbookRequest request = HandbookRequest.builder()
                .title("Tiêu đề mới")
                .content("Nội dung mới")
                .topic("RELAXATION")
                .status("PUBLISHED")
                .build();

        HandbookResponse updated = HandbookResponse.builder()
                .id(5L)
                .title("Tiêu đề mới")
                .topic("RELAXATION")
                .status("PUBLISHED")
                .build();

        when(handbookService.updateHandbook(eq(5L), any(HandbookRequest.class), eq("admin01")))
                .thenReturn(updated);

        mockMvc.perform(put("/api/admin/handbooks/5")
                        .principal(adminPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Tiêu đề mới"));

        HandbookResponse hidden = HandbookResponse.builder()
                .id(5L)
                .status("HIDDEN")
                .build();
        when(handbookService.updateHandbookStatus(5L, "HIDDEN")).thenReturn(hidden);

        mockMvc.perform(patch("/api/admin/handbooks/5/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "HIDDEN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("HIDDEN"));

        HandbookResponse published = HandbookResponse.builder()
                .id(5L)
                .status("PUBLISHED")
                .build();
        when(handbookService.updateHandbookStatus(5L, "PUBLISHED")).thenReturn(published);

        mockMvc.perform(patch("/api/admin/handbooks/5/status")
                        .param("status", "PUBLISHED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));

        mockMvc.perform(delete("/api/admin/handbooks/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        verify(handbookService).deleteHandbook(5L);
    }

    @Test
    @DisplayName("POST /api/admin/handbooks/images - Tải ảnh minh họa cẩm nang lên Cloudinary thành công (201 Created)")
    void uploadHandbookImage_Success() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "cover.png", "image/png", "png-bytes".getBytes(StandardCharsets.UTF_8));
        UploadedImageResponse uploaded = UploadedImageResponse.builder()
                .url("https://res.cloudinary.com/kppsmr1h/image/upload/v1/unicare/handbooks/cover.png")
                .secureUrl("https://res.cloudinary.com/kppsmr1h/image/upload/v1/unicare/handbooks/cover.png")
                .publicId("unicare/handbooks/cover")
                .format("png")
                .build();

        when(imageStorageService.uploadImage(any(), eq("unicare/handbooks"))).thenReturn(uploaded);

        mockMvc.perform(multipart("/api/admin/handbooks/images").file(file))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.secureUrl").value(uploaded.getSecureUrl()))
                .andExpect(jsonPath("$.data.publicId").value("unicare/handbooks/cover"));
    }

    @Test
    @DisplayName("Kiểm tra annotation @PreAuthorize chỉ cho phép BAN_QUAN_LY")
    void controllerRequiresManagerRole() {
        PreAuthorize annotation = AdminHandbookController.class.getAnnotation(PreAuthorize.class);
        assertThat(annotation).isNotNull();
        assertThat(annotation.value()).isEqualTo("hasRole('BAN_QUAN_LY')");
    }
}
