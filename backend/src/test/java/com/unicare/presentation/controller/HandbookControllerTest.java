package com.unicare.presentation.controller;

import com.unicare.application.dto.response.HandbookResponse;
import com.unicare.application.service.HandbookService;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.presentation.advice.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class HandbookControllerTest {

    private MockMvc mockMvc;

    @Mock
    private HandbookService handbookService;

    @InjectMocks
    private HandbookController handbookController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(handbookController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/handbooks - Trả về danh sách cẩm nang PUBLISHED (200 OK)")
    void getPublishedHandbooks_Success() throws Exception {
        HandbookResponse item = HandbookResponse.builder()
                .id(1L)
                .title("Thư giãn cơ bắp")
                .content("Nội dung bài viết")
                .topic("RELAXATION")
                .status("PUBLISHED")
                .publishedAt(OffsetDateTime.now())
                .publisherId(1L)
                .publisherName("Phòng CTSV")
                .build();

        when(handbookService.getPublishedHandbooks("thư giãn", "RELAXATION"))
                .thenReturn(List.of(item));

        mockMvc.perform(get("/api/handbooks")
                        .param("keyword", "thư giãn")
                        .param("topic", "RELAXATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].title").value("Thư giãn cơ bắp"))
                .andExpect(jsonPath("$.data[0].topic").value("RELAXATION"));
    }

    @Test
    @DisplayName("GET /api/handbooks/{id} - Xem chi tiết cẩm nang thành công (200 OK)")
    void getPublishedHandbookById_Success() throws Exception {
        HandbookResponse item = HandbookResponse.builder()
                .id(1L)
                .title("Thư giãn cơ bắp")
                .content("Nội dung bài viết")
                .topic("RELAXATION")
                .status("PUBLISHED")
                .publishedAt(OffsetDateTime.now())
                .publisherId(1L)
                .publisherName("Phòng CTSV")
                .build();

        when(handbookService.getPublishedHandbookById(1L)).thenReturn(item);

        mockMvc.perform(get("/api/handbooks/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.title").value("Thư giãn cơ bắp"));
    }

    @Test
    @DisplayName("GET /api/handbooks/{id} - Trả về 404 nếu không tìm thấy hoặc bài đang ẩn")
    void getPublishedHandbookById_NotFound() throws Exception {
        when(handbookService.getPublishedHandbookById(99L))
                .thenThrow(new ResourceNotFoundException("Không tìm thấy bài viết cẩm nang với mã ID: 99"));

        mockMvc.perform(get("/api/handbooks/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Kiểm tra annotation @PreAuthorize cho phép người dùng đã đăng nhập")
    void controllerRequiresAuthenticatedUser() {
        PreAuthorize annotation = HandbookController.class.getAnnotation(PreAuthorize.class);
        assertThat(annotation).isNotNull();
        assertThat(annotation.value()).isEqualTo("isAuthenticated()");
    }
}
