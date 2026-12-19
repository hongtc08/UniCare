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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class DoctorHandbookControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private HandbookService handbookService;

    @Mock
    private ImageStorageService imageStorageService;

    private Principal doctorPrincipal;

    @BeforeEach
    void setUp() {
        DoctorHandbookController controller = new DoctorHandbookController(
                handbookService, imageStorageService, "unicare/handbooks");
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        doctorPrincipal = () -> "bs01";
    }

    @Test
    @DisplayName("Kiểm tra annotation @PreAuthorize chỉ cho phép NHAN_VIEN_Y_TE trên DoctorHandbookController")
    void controllerRequiresDoctorRole() {
        PreAuthorize annotation = DoctorHandbookController.class.getAnnotation(PreAuthorize.class);
        assertThat(annotation).isNotNull();
        assertThat(annotation.value()).isEqualTo("hasRole('NHAN_VIEN_Y_TE')");
    }

    @Test
    @DisplayName("POST / PUT / GET /api/doctor/handbooks và upload ảnh thành công")
    void doctorHandbookCrudAndUpload_Success() throws Exception {
        HandbookRequest request = HandbookRequest.builder()
                .title("Kỹ thuật giảm lo âu trước kỳ thi")
                .content("Hít thở đều và chia nhỏ kế hoạch ôn tập...")
                .topic("ANXIETY_COPING")
                .build();

        HandbookResponse pending = HandbookResponse.builder()
                .id(20L)
                .title("Kỹ thuật giảm lo âu trước kỳ thi")
                .topic("ANXIETY_COPING")
                .status("PENDING")
                .authorId(3L)
                .authorName("ThS. Nguyễn Tâm Lý")
                .build();

        when(handbookService.createDoctorHandbook(any(HandbookRequest.class), eq("bs01")))
                .thenReturn(pending);
        mockMvc.perform(post("/api/doctor/handbooks")
                        .principal(doctorPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.id").value(20));

        when(handbookService.updateDoctorHandbook(eq(20L), any(HandbookRequest.class), eq("bs01")))
                .thenReturn(pending);
        mockMvc.perform(put("/api/doctor/handbooks/20")
                        .principal(doctorPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        when(handbookService.getDoctorHandbooks("bs01", null, null, "PENDING"))
                .thenReturn(List.of(pending));
        mockMvc.perform(get("/api/doctor/handbooks").principal(doctorPrincipal).param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(20));

        when(handbookService.getDoctorHandbookById(20L, "bs01")).thenReturn(pending);
        mockMvc.perform(get("/api/doctor/handbooks/20").principal(doctorPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(20));

        MockMultipartFile file = new MockMultipartFile(
                "file", "cover.png", "image/png", "png-bytes".getBytes(StandardCharsets.UTF_8));
        UploadedImageResponse uploaded = UploadedImageResponse.builder()
                .url("https://res.cloudinary.com/demo/image/upload/v1/unicare/handbooks/cover.png")
                .secureUrl("https://res.cloudinary.com/demo/image/upload/v1/unicare/handbooks/cover.png")
                .publicId("unicare/handbooks/cover")
                .format("png")
                .build();
        when(imageStorageService.uploadImage(any(), eq("unicare/handbooks"))).thenReturn(uploaded);

        mockMvc.perform(multipart("/api/doctor/handbooks/images").file(file))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.publicId").value("unicare/handbooks/cover"));
    }
}
