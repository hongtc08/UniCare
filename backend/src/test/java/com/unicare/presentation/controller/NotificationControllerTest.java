package com.unicare.presentation.controller;

import com.unicare.application.dto.response.NotificationItemResponse;
import com.unicare.application.dto.response.NotificationListResponse;
import com.unicare.application.service.NotificationService;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.presentation.advice.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class NotificationControllerTest {

    private MockMvc mockMvc;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private NotificationController notificationController;

    private NotificationItemResponse sampleItem;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(notificationController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        sampleItem = new NotificationItemResponse(
                501L,
                100L,
                "BROADCAST",
                "Chăm sóc tâm lý",
                "Tuần lễ Sức khỏe Tinh thần",
                "Mời sinh viên tham gia sàng lọc DASS-21 định kỳ.",
                false,
                null,
                OffsetDateTime.parse("2026-12-06T08:00:00+07:00")
        );
    }

    @Test
    @DisplayName("GET /api/notifications - Trả về unreadCount và danh sách items có khóa JSON isRead chuẩn xác")
    void getMyNotifications_ReturnsUnreadCountAndItems() throws Exception {
        NotificationListResponse listResponse = new NotificationListResponse(1L, List.of(sampleItem));
        when(notificationService.getMyNotifications("24520001", false, null)).thenReturn(listResponse);

        mockMvc.perform(get("/api/notifications")
                        .principal(() -> "24520001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.unreadCount").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(501))
                .andExpect(jsonPath("$.data.items[0].type").value("BROADCAST"))
                .andExpect(jsonPath("$.data.items[0].title").value("Tuần lễ Sức khỏe Tinh thần"))
                .andExpect(jsonPath("$.data.items[0].isRead").value(false));

        when(notificationService.getMyNotifications(null, true, "BROADCAST"))
                .thenThrow(new AccessDeniedException("Yêu cầu đăng nhập để thực hiện thao tác này"));

        mockMvc.perform(get("/api/notifications")
                        .param("unreadOnly", "true")
                        .param("type", "BROADCAST"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("PUT /api/notifications/{id}/read - Đánh dấu đã đọc thành công và xử lý 403/404")
    void markAsRead_Responses() throws Exception {
        sampleItem.setIsRead(true);
        sampleItem.setReadAt(OffsetDateTime.parse("2026-12-06T09:00:00+07:00"));

        when(notificationService.markAsRead(501L, "24520001")).thenReturn(sampleItem);
        when(notificationService.markAsRead(502L, "24520001"))
                .thenThrow(new AccessDeniedException("Bạn không có quyền đánh dấu đã đọc thông báo của người dùng khác"));
        when(notificationService.markAsRead(999L, null))
                .thenThrow(new ResourceNotFoundException("Không tìm thấy thông báo với mã ID: 999"));

        mockMvc.perform(put("/api/notifications/501/read")
                        .principal(() -> "24520001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(501))
                .andExpect(jsonPath("$.data.isRead").value(true))
                .andExpect(jsonPath("$.data.readAt").exists());

        mockMvc.perform(put("/api/notifications/502/read")
                        .principal(() -> "24520001"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền đánh dấu đã đọc thông báo của người dùng khác"));

        mockMvc.perform(put("/api/notifications/999/read"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("PUT /api/notifications/read-all - Đánh dấu tất cả đã đọc thành công")
    void markAllAsRead_Responses() throws Exception {
        when(notificationService.markAllAsRead("24520001")).thenReturn(3);
        when(notificationService.markAllAsRead(null))
                .thenThrow(new AccessDeniedException("Yêu cầu đăng nhập để thực hiện thao tác này"));

        mockMvc.perform(put("/api/notifications/read-all")
                        .principal(() -> "24520001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.updatedCount").value(3))
                .andExpect(jsonPath("$.data.unreadCount").value(0));

        mockMvc.perform(put("/api/notifications/read-all"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }
}
