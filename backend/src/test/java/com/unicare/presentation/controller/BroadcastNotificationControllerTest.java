package com.unicare.presentation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.unicare.application.dto.request.BroadcastNotificationRequest;
import com.unicare.application.dto.response.BroadcastNotificationResponse;
import com.unicare.application.service.BroadcastNotificationService;
import com.unicare.common.exception.BadRequestException;
import com.unicare.presentation.advice.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.security.Principal;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class BroadcastNotificationControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private BroadcastNotificationService broadcastNotificationService;

    @InjectMocks
    private BroadcastNotificationController controller;

    private Principal managerPrincipal;
    private BroadcastNotificationResponse sentResponse;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        objectMapper = new ObjectMapper();
        managerPrincipal = () -> "ctsv01";

        sentResponse = BroadcastNotificationResponse.builder()
                .id(10L)
                .type("BROADCAST")
                .topic("MENTAL_HEALTH")
                .title("Hội thảo chăm sóc sức khỏe tinh thần")
                .content("Nội dung chi tiết")
                .targetScope("FACULTY")
                .scopeValue("1,2")
                .facultyIds(List.of(1, 2))
                .status("SENT")
                .authorId(1L)
                .authorName("Phòng CTSV")
                .recipientCount(45L)
                .createdAt(OffsetDateTime.now())
                .build();
    }

    @Test
    @DisplayName("GET /api/admin/broadcast-notifications & /{id}: Trả danh sách và chi tiết (200 OK)")
    void getBroadcasts_Success() throws Exception {
        when(broadcastNotificationService.getAllBroadcasts("ctsv01")).thenReturn(List.of(sentResponse));
        when(broadcastNotificationService.getBroadcastById(10L, "ctsv01")).thenReturn(sentResponse);

        mockMvc.perform(get("/api/admin/broadcast-notifications").principal(managerPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(10))
                .andExpect(jsonPath("$.data[0].recipientCount").value(45));

        mockMvc.perform(get("/api/admin/broadcast-notifications/10").principal(managerPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.targetScope").value("FACULTY"))
                .andExpect(jsonPath("$.data.facultyIds[0]").value(1));
    }

    @Test
    @DisplayName("POST & PUT /api/admin/broadcast-notifications: Tạo mới (201) và cập nhật (200/400)")
    void createAndUpdateBroadcast_Responses() throws Exception {
        when(broadcastNotificationService.createBroadcast(any(BroadcastNotificationRequest.class), eq("ctsv01")))
                .thenReturn(sentResponse);

        BroadcastNotificationRequest req = BroadcastNotificationRequest.builder()
                .title("Hội thảo chăm sóc sức khỏe tinh thần")
                .content("Nội dung chi tiết")
                .topic("MENTAL_HEALTH")
                .targetScope("FACULTY")
                .facultyIds(List.of(1, 2))
                .status("SENT")
                .build();

        mockMvc.perform(post("/api/admin/broadcast-notifications")
                        .principal(managerPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.recipientCount").value(45));

        when(broadcastNotificationService.updateBroadcast(eq(10L), any(BroadcastNotificationRequest.class), eq("ctsv01")))
                .thenThrow(new BadRequestException("Thông báo đã phát hành (SENT) không thể chỉnh sửa"));

        mockMvc.perform(put("/api/admin/broadcast-notifications/10")
                        .principal(managerPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Kiểm tra @PreAuthorize cấp class chỉ cho phép BAN_QUAN_LY")
    void controllerRequiresBanQuanLy() {
        PreAuthorize annotation = BroadcastNotificationController.class.getAnnotation(PreAuthorize.class);
        assertThat(annotation).isNotNull();
        assertThat(annotation.value()).isEqualTo("hasRole('BAN_QUAN_LY')");
    }
}
