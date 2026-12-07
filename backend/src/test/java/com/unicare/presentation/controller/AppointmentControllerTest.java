package com.unicare.presentation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.unicare.application.dto.request.CancelAppointmentRequest;
import com.unicare.application.dto.request.CreateAppointmentRequest;
import com.unicare.application.dto.request.RescheduleAppointmentRequest;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.security.Principal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AppointmentControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private AppointmentService appointmentService;

    @InjectMocks
    private AppointmentController appointmentController;

    private AppointmentResponse sampleResponse;
    private Principal mockPrincipal;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(appointmentController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        objectMapper = new ObjectMapper();
        mockPrincipal = () -> "sv001";

        sampleResponse = AppointmentResponse.builder()
                .id(1L)
                .appointmentCode("LH2611040001")
                .studentId(10L)
                .shiftId(102L)
                .status("CONFIRMED")
                .build();
    }

    @Test
    @DisplayName("POST /api/appointments - Sinh viên đặt lịch hẹn thành công (201 Created)")
    void createAppointment_Success() throws Exception {
        CreateAppointmentRequest request = new CreateAppointmentRequest(102L, "Đau đầu sốt nhẹ");

        when(appointmentService.createAppointment(any(CreateAppointmentRequest.class), eq("sv001")))
                .thenReturn(sampleResponse);

        mockMvc.perform(post("/api/appointments")
                        .principal(mockPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1L))
                .andExpect(jsonPath("$.data.appointmentCode").value("LH2611040001"))
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));
    }

    @Test
    @DisplayName("POST /api/appointments - Lỗi Validation khi thiếu shiftId")
    void createAppointment_ValidationError() throws Exception {
        CreateAppointmentRequest request = new CreateAppointmentRequest(null, "Đau đầu");

        mockMvc.perform(post("/api/appointments")
                        .principal(mockPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("PUT /api/appointments/{id}/cancel - Thành công")
    void cancelAppointment_Success() throws Exception {
        CancelAppointmentRequest request = new CancelAppointmentRequest("Em có lịch thi");
        sampleResponse.setStatus("CANCELED");
        sampleResponse.setCanceledBy("STUDENT");

        when(appointmentService.cancelAppointment(eq(1L), any(CancelAppointmentRequest.class), eq("sv001")))
                .thenReturn(sampleResponse);

        mockMvc.perform(put("/api/appointments/1/cancel")
                        .principal(mockPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("CANCELED"));
    }

    @Test
    @DisplayName("PUT /api/appointments/{id}/cancel - Lỗi Validation khi để trống lý do")
    void cancelAppointment_ValidationError() throws Exception {
        CancelAppointmentRequest request = new CancelAppointmentRequest("");

        mockMvc.perform(put("/api/appointments/1/cancel")
                        .principal(mockPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("PUT /api/appointments/{id}/reschedule - Thành công")
    void rescheduleAppointment_Success() throws Exception {
        RescheduleAppointmentRequest request = new RescheduleAppointmentRequest(102L, "Dời sang chiều");
        sampleResponse.setShiftId(102L);

        when(appointmentService.rescheduleAppointment(eq(1L), any(RescheduleAppointmentRequest.class), eq("sv001")))
                .thenReturn(sampleResponse);

        mockMvc.perform(put("/api/appointments/1/reschedule")
                        .principal(mockPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.shiftId").value(102L));
    }

    @Test
    @DisplayName("PUT /api/appointments/{id}/reschedule - Lỗi Validation khi thiếu newShiftId")
    void rescheduleAppointment_ValidationError() throws Exception {
        RescheduleAppointmentRequest request = new RescheduleAppointmentRequest(null, "Dời sang chiều");

        mockMvc.perform(put("/api/appointments/1/reschedule")
                        .principal(mockPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/appointments/my-appointments - Lấy danh sách thành công")
    void getMyAppointments_Success() throws Exception {
        when(appointmentService.getStudentAppointments("sv001", null))
                .thenReturn(List.of(sampleResponse));

        mockMvc.perform(get("/api/appointments/my-appointments")
                        .principal(mockPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(1L));
    }

    @Test
    @DisplayName("GET /api/appointments/my-appointments - Lọc theo trạng thái thành công")
    void getMyAppointments_WithStatusFilter() throws Exception {
        when(appointmentService.getStudentAppointments("sv001", "CONFIRMED"))
                .thenReturn(List.of(sampleResponse));

        mockMvc.perform(get("/api/appointments/my-appointments")
                        .param("status", "CONFIRMED")
                        .principal(mockPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("GET /api/appointments/{id} - Lấy chi tiết lịch hẹn thành công")
    void getAppointmentById_Success() throws Exception {
        when(appointmentService.getAppointmentById(1L, "sv001"))
                .thenReturn(sampleResponse);

        mockMvc.perform(get("/api/appointments/1")
                        .principal(mockPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1L));
    }

    @Test
    @DisplayName("PUT /api/appointments/{id}/cancel & reschedule - Phòng CTSV thực hiện thành công với canceledBy MANAGER")
    void managerCancelAndReschedule_Success() throws Exception {
        Principal adminPrincipal = () -> "admin01";
        CancelAppointmentRequest cancelReq = new CancelAppointmentRequest("CTSV hủy thay");
        AppointmentResponse canceledResp = AppointmentResponse.builder()
                .id(1L)
                .status("CANCELED")
                .canceledBy("MANAGER")
                .build();

        when(appointmentService.cancelAppointment(eq(1L), any(CancelAppointmentRequest.class), eq("admin01")))
                .thenReturn(canceledResp);

        mockMvc.perform(put("/api/appointments/1/cancel")
                        .principal(adminPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.canceledBy").value("MANAGER"));

        RescheduleAppointmentRequest rescheduleReq = new RescheduleAppointmentRequest(102L, "CTSV dời thay");
        AppointmentResponse rescheduledResp = AppointmentResponse.builder()
                .id(1L)
                .shiftId(102L)
                .status("CONFIRMED")
                .canceledBy("MANAGER")
                .build();

        when(appointmentService.rescheduleAppointment(eq(1L), any(RescheduleAppointmentRequest.class), eq("admin01")))
                .thenReturn(rescheduledResp);

        mockMvc.perform(put("/api/appointments/1/reschedule")
                        .principal(adminPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rescheduleReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shiftId").value(102L))
                .andExpect(jsonPath("$.data.canceledBy").value("MANAGER"));
    }
}
