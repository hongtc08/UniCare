package com.unicare.presentation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.unicare.application.dto.request.VerifyCounselingResultRequest;
import com.unicare.application.dto.response.CounselingResultResponse;
import com.unicare.application.service.CounselingResultService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminCounselingResultControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private CounselingResultService counselingResultService;

    @InjectMocks
    private AdminCounselingResultController controller;

    private Principal managerPrincipal;
    private CounselingResultResponse pendingResponse;
    private CounselingResultResponse verifiedResponse;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        objectMapper = new ObjectMapper();
        managerPrincipal = () -> "ctsv01";

        pendingResponse = CounselingResultResponse.builder()
                .id(101L)
                .checkupCode("PK26120101")
                .appointmentId(50L)
                .appointmentCode("LH26120050")
                .studentCode("24520579")
                .studentName("Tăng Chấn Hồng")
                .doctorName("ThS. Nguyễn Tâm Lý")
                .priorityLevel("HIGH")
                .schoolSupportSuggestion("Hỗ trợ gia hạn bài tập")
                .ctsvVerified(false)
                .status("COMPLETED")
                .build();

        verifiedResponse = CounselingResultResponse.builder()
                .id(101L)
                .checkupCode("PK26120101")
                .appointmentId(50L)
                .appointmentCode("LH26120050")
                .studentCode("24520579")
                .studentName("Tăng Chấn Hồng")
                .doctorName("ThS. Nguyễn Tâm Lý")
                .priorityLevel("HIGH")
                .schoolSupportSuggestion("Hỗ trợ gia hạn bài tập")
                .ctsvVerified(true)
                .ctsvVerifiedAt(OffsetDateTime.now())
                .ctsvVerifiedById(1L)
                .ctsvVerifiedByName("Phòng CTSV")
                .ctsvNote("Đã tiếp nhận")
                .status("COMPLETED")
                .build();
    }

    @Test
    @DisplayName("Kiểm tra phân quyền @PreAuthorize BAN_QUAN_LY ở cấp controller")
    void controllerSecurityAnnotation() {
        PreAuthorize preAuthorize = AdminCounselingResultController.class.getAnnotation(PreAuthorize.class);
        assertThat(preAuthorize).isNotNull();
        assertThat(preAuthorize.value()).isEqualTo("hasRole('BAN_QUAN_LY')");
    }

    @Test
    @DisplayName("GET /api/admin/counseling-results: Trả danh sách kết quả tư vấn cho CTSV (200 OK)")
    void getCompletedCounselingResults_Success() throws Exception {
        when(counselingResultService.getCompletedCounselingResults("ctsv01", false, "HIGH"))
                .thenReturn(List.of(pendingResponse));

        mockMvc.perform(get("/api/admin/counseling-results")
                        .param("verified", "false")
                        .param("priorityLevel", "HIGH")
                        .principal(managerPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].checkupCode").value("PK26120101"))
                .andExpect(jsonPath("$.data[0].priorityLevel").value("HIGH"))
                .andExpect(jsonPath("$.data[0].ctsvVerified").value(false));
    }

    @Test
    @DisplayName("PATCH /api/admin/counseling-results/{id}/verify: Xác nhận tiếp nhận thành công (200 OK) và bắt lỗi 400")
    void verifyCounselingResult_SuccessAndBadRequest() throws Exception {
        when(counselingResultService.verifyCounselingResult(eq(101L), any(VerifyCounselingResultRequest.class), eq("ctsv01")))
                .thenReturn(verifiedResponse);

        VerifyCounselingResultRequest req = VerifyCounselingResultRequest.builder()
                .ctsvNote("Đã tiếp nhận")
                .build();

        mockMvc.perform(patch("/api/admin/counseling-results/101/verify")
                        .principal(managerPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.ctsvVerified").value(true))
                .andExpect(jsonPath("$.data.ctsvNote").value("Đã tiếp nhận"));

        when(counselingResultService.verifyCounselingResult(eq(102L), eq(null), eq("ctsv01")))
                .thenThrow(new BadRequestException("Đã xác nhận trước đó"));

        mockMvc.perform(patch("/api/admin/counseling-results/102/verify")
                        .principal(managerPrincipal))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // Kiểm tra nhánh principal == null ở cả GET và PATCH
        when(counselingResultService.getCompletedCounselingResults(null, null, null))
                .thenReturn(List.of());
        mockMvc.perform(get("/api/admin/counseling-results"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());

        when(counselingResultService.verifyCounselingResult(101L, null, null))
                .thenReturn(verifiedResponse);
        mockMvc.perform(patch("/api/admin/counseling-results/101/verify"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ctsvVerified").value(true));
    }
}
