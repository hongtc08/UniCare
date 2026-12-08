package com.unicare.presentation.controller;

import com.unicare.application.dto.response.AppointmentResponse;
import com.unicare.application.service.AppointmentService;
import com.unicare.presentation.advice.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminAppointmentControllerTest {

    private MockMvc mockMvc;

    @Mock
    private AppointmentService appointmentService;

    @InjectMocks
    private AdminAppointmentController adminAppointmentController;

    private AppointmentResponse sampleAppointment;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(adminAppointmentController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        sampleAppointment = AppointmentResponse.builder()
                .id(1L)
                .appointmentCode("LH2612080001")
                .studentId(10L)
                .studentCode("24520001")
                .studentName("Nguyễn Văn Sinh")
                .classCode("SE104.O11")
                .className("Kỹ thuật phần mềm K19")
                .facultyId(1)
                .facultyName("Công nghệ Phần mềm")
                .doctorId(5L)
                .doctorName("ThS. Nguyễn Tâm Lý")
                .shiftDate(LocalDate.of(2026, 12, 15))
                .startTime(LocalTime.of(8, 0))
                .endTime(LocalTime.of(8, 30))
                .status("CONFIRMED")
                .build();
    }

    @Test
    @DisplayName("Kiểm tra annotation @PreAuthorize chỉ cho phép BAN_QUAN_LY trên AdminAppointmentController")
    void controllerRequiresManagerRole() {
        PreAuthorize annotation = AdminAppointmentController.class.getAnnotation(PreAuthorize.class);
        assertThat(annotation).isNotNull();
        assertThat(annotation.value()).isEqualTo("hasRole('BAN_QUAN_LY')");
    }

    @Test
    @DisplayName("GET /api/admin/appointments - Lọc đa tiêu chí (keyword/search, doctorId, facultyId, date, startTime/fromTime, status)")
    void getAdminAppointments_WithAllFiltersAndAliases() throws Exception {
        LocalDate date = LocalDate.of(2026, 12, 15);
        LocalTime slotStart = LocalTime.of(8, 0);

        when(appointmentService.getAdminAppointments("ctsv01", "24520001", 5L, 1, date, slotStart, "CONFIRMED"))
                .thenReturn(List.of(sampleAppointment));

        mockMvc.perform(get("/api/admin/appointments")
                        .principal(() -> "ctsv01")
                        .param("keyword", "24520001")
                        .param("doctorId", "5")
                        .param("facultyId", "1")
                        .param("date", "2026-12-15")
                        .param("startTime", "08:00")
                        .param("status", "CONFIRMED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].appointmentCode").value("LH2612080001"))
                .andExpect(jsonPath("$.data[0].facultyId").value(1))
                .andExpect(jsonPath("$.data[0].facultyName").value("Công nghệ Phần mềm"))
                .andExpect(jsonPath("$.data[0].className").value("Kỹ thuật phần mềm K19"));

        // Kiểm tra fallback tham số search & fromTime khi keyword/startTime rỗng
        when(appointmentService.getAdminAppointments("ctsv01", "LH2612", null, null, null, LocalTime.of(9, 30), null))
                .thenReturn(List.of(sampleAppointment));

        mockMvc.perform(get("/api/admin/appointments")
                        .principal(() -> "ctsv01")
                        .param("keyword", "   ")
                        .param("search", "LH2612")
                        .param("fromTime", "09:30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // Kiểm tra khi chưa đăng nhập (principal == null -> 403 Forbidden)
        when(appointmentService.getAdminAppointments(null, null, null, null, null, null, null))
                .thenThrow(new AccessDeniedException("Yêu cầu đăng nhập để thực hiện thao tác này"));

        mockMvc.perform(get("/api/admin/appointments"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }
}
