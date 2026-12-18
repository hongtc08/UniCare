package com.unicare.presentation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.unicare.application.dto.request.CreateMedicalCheckupRequest;
import com.unicare.application.dto.request.CreateTransferRecordRequest;
import com.unicare.application.dto.request.UpdateMedicalCheckupRequest;
import com.unicare.application.dto.response.MedicalCheckupDetailResponse;
import com.unicare.application.dto.response.TransferRecordResponse;
import com.unicare.application.dto.response.TransferReferralPrintResponse;
import com.unicare.application.service.MedicalCheckupService;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.DuplicateResourceException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.presentation.advice.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.lang.reflect.Method;
import java.security.Principal;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class MedicalCheckupControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private MedicalCheckupService medicalCheckupService;

    @InjectMocks
    private MedicalCheckupController medicalCheckupController;

    private MedicalCheckupDetailResponse sampleDetailResponse;
    private MedicalCheckupDetailResponse completedDetailResponse;
    private Principal mockPrincipal;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(medicalCheckupController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        objectMapper = new ObjectMapper();
        mockPrincipal = () -> "cg001";

        sampleDetailResponse = MedicalCheckupDetailResponse.builder()
                .id(1L)
                .checkupCode("PK2611040001")
                .checkupType("PSYCHOLOGICAL")
                .checkupTypeLabel("Tư vấn tâm lý")
                .timelineCategory("PSYCHOLOGICAL")
                .studentId(10L)
                .studentCode("24521234")
                .studentName("Nguyễn Văn Sinh Viên")
                .staffId(20L)
                .doctorName("Chuyên gia tâm lý Nguyễn Văn A")
                .appointmentId(100L)
                .appointmentCode("LH2611120001")
                .symptoms("Lo âu, khó ngủ trước kỳ thi")
                .diagnosisNotes("Căng thẳng học đường mức nhẹ")
                .treatmentSuggestions("Thực hành thở 4-7-8, nghỉ ngơi hợp lý")
                .status("DRAFT")
                .build();

        completedDetailResponse = MedicalCheckupDetailResponse.builder()
                .id(1L)
                .checkupCode("PK2611040001")
                .checkupType("PSYCHOLOGICAL")
                .checkupTypeLabel("Tư vấn tâm lý")
                .timelineCategory("PSYCHOLOGICAL")
                .studentId(10L)
                .studentCode("24521234")
                .studentName("Nguyễn Văn Sinh Viên")
                .staffId(20L)
                .doctorName("Chuyên gia tâm lý Nguyễn Văn A")
                .appointmentId(100L)
                .appointmentCode("LH2611120001")
                .symptoms("Lo âu, khó ngủ trước kỳ thi")
                .diagnosisNotes("Căng thẳng học đường mức nhẹ")
                .treatmentSuggestions("Thực hành thở 4-7-8, nghỉ ngơi hợp lý")
                .priorityLevel("MEDIUM")
                .schoolSupportSuggestion("Theo dõi thêm từ cố vấn học tập")
                .ctsvVerified(false)
                .status("COMPLETED")
                .completedAt(OffsetDateTime.now())
                .build();
    }

    @Test
    @DisplayName("POST /api/medical-records: Tiếp nhận từ lịch hẹn CONFIRMED và tạo phiếu DRAFT thành công (201 Created)")
    void createCheckup_Draft_Success() throws Exception {
        when(medicalCheckupService.createCheckup(any(CreateMedicalCheckupRequest.class), eq("cg001")))
                .thenReturn(sampleDetailResponse);

        CreateMedicalCheckupRequest request = CreateMedicalCheckupRequest.builder()
                .appointmentId(100L)
                .symptoms("Lo âu, khó ngủ trước kỳ thi")
                .diagnosisNotes("Căng thẳng học đường mức nhẹ")
                .treatmentSuggestions("Thực hành thở 4-7-8")
                .status("DRAFT")
                .build();

        mockMvc.perform(post("/api/medical-records")
                        .principal(mockPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Tiếp nhận sinh viên và tạo phiếu tư vấn tâm lý thành công"))
                .andExpect(jsonPath("$.data.id").value(1L))
                .andExpect(jsonPath("$.data.checkupType").value("PSYCHOLOGICAL"))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));
    }

    @Test
    @DisplayName("POST /api/medical-records: Tiếp nhận từ lịch hẹn và hoàn tất ngay (201 Created)")
    void createCheckup_AndComplete_Success() throws Exception {
        when(medicalCheckupService.createCheckup(any(CreateMedicalCheckupRequest.class), eq("cg001")))
                .thenReturn(completedDetailResponse);

        CreateMedicalCheckupRequest request = CreateMedicalCheckupRequest.builder()
                .appointmentId(100L)
                .symptoms("Lo âu kéo dài")
                .diagnosisNotes("Rối loạn lo âu nhẹ")
                .treatmentSuggestions("Tập thư giãn, duy trì ngủ đủ giấc")
                .priorityLevel("MEDIUM")
                .schoolSupportSuggestion("Theo dõi thêm từ cố vấn học tập")
                .status("COMPLETED")
                .build();

        mockMvc.perform(post("/api/medical-records")
                        .principal(mockPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Tiếp nhận và hoàn tất phiếu tư vấn tâm lý thành công"))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.priorityLevel").value("MEDIUM"))
                .andExpect(jsonPath("$.data.schoolSupportSuggestion").value("Theo dõi thêm từ cố vấn học tập"))
                .andExpect(jsonPath("$.data.ctsvVerified").value(false));
    }

    @Test
    @DisplayName("POST /api/medical-records: Lịch hẹn đã được lập phiếu tư vấn trước đó -> 409 Conflict")
    void createCheckup_DuplicateAppointment_Conflict() throws Exception {
        when(medicalCheckupService.createCheckup(any(CreateMedicalCheckupRequest.class), eq("cg001")))
                .thenThrow(new DuplicateResourceException("Lịch hẹn này đã được tiếp nhận và lập phiếu tư vấn tâm lý trước đó"));

        CreateMedicalCheckupRequest request = CreateMedicalCheckupRequest.builder()
                .appointmentId(100L)
                .build();

        mockMvc.perform(post("/api/medical-records")
                        .principal(mockPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("PUT /api/medical-records/{id}: Lưu nháp (DRAFT) và Hoàn tất (COMPLETED) phiếu tư vấn thành công (200 OK)")
    void updateCheckup_DraftAndComplete_Success() throws Exception {
        when(medicalCheckupService.updateCheckup(eq(1L), any(UpdateMedicalCheckupRequest.class), eq("cg001")))
                .thenReturn(sampleDetailResponse);

        UpdateMedicalCheckupRequest draftReq = UpdateMedicalCheckupRequest.builder()
                .symptoms("Lo âu trước kỳ thi")
                .diagnosisNotes("Căng thẳng học đường")
                .status("DRAFT")
                .build();

        mockMvc.perform(put("/api/medical-records/1")
                        .principal(mockPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(draftReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Lưu nháp phiếu tư vấn tâm lý thành công"))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));

        when(medicalCheckupService.updateCheckup(eq(1L), any(UpdateMedicalCheckupRequest.class), eq("cg001")))
                .thenReturn(completedDetailResponse);

        UpdateMedicalCheckupRequest completeReq = UpdateMedicalCheckupRequest.builder()
                .symptoms("Lo âu trước kỳ thi")
                .diagnosisNotes("Căng thẳng học đường")
                .treatmentSuggestions("Thực hành hít thở 4-7-8")
                .status("COMPLETED")
                .build();

        mockMvc.perform(put("/api/medical-records/1")
                        .principal(mockPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(completeReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Hoàn tất buổi tư vấn và khóa phiếu tư vấn tâm lý thành công"))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
    }

    @Test
    @DisplayName("PUT /api/medical-records/{id}: Chặn sửa khi phiếu đã COMPLETED (400 Bad Request)")
    void updateCheckup_BlockedWhenCompleted() throws Exception {
        when(medicalCheckupService.updateCheckup(eq(1L), any(UpdateMedicalCheckupRequest.class), eq("cg001")))
                .thenThrow(new BadRequestException("Phiếu tư vấn tâm lý đã hoàn tất (COMPLETED), hồ sơ đã bị khóa Read-only vĩnh viễn và không thể chỉnh sửa"));

        UpdateMedicalCheckupRequest req = UpdateMedicalCheckupRequest.builder()
                .symptoms("Cố tình sửa")
                .build();

        mockMvc.perform(put("/api/medical-records/1")
                        .principal(mockPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Phiếu tư vấn tâm lý đã hoàn tất (COMPLETED), hồ sơ đã bị khóa Read-only vĩnh viễn và không thể chỉnh sửa"));
    }

    @Test
    @DisplayName("PUT /api/medical-records/{id}/complete: Hoàn tất trực tiếp phiếu tư vấn thành công (200 OK)")
    void completeCheckup_Success() throws Exception {
        when(medicalCheckupService.completeCheckup(eq(1L), eq("cg001")))
                .thenReturn(completedDetailResponse);

        mockMvc.perform(put("/api/medical-records/1/complete")
                        .principal(mockPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Hoàn tất buổi tư vấn và khóa phiếu tư vấn tâm lý thành công"))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
    }

    @Test
    @DisplayName("DELETE /api/medical-records/{id}: Xóa phiếu nháp DRAFT thành công và chặn xóa khi COMPLETED")
    void deleteCheckup_DraftSuccess_CompletedBlocked() throws Exception {
        doNothing().when(medicalCheckupService).deleteCheckup(1L, "cg001");

        mockMvc.perform(delete("/api/medical-records/1")
                        .principal(mockPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Xóa phiếu tư vấn tâm lý nháp thành công"));

        doThrow(new BadRequestException("Phiếu tư vấn tâm lý đã hoàn tất (COMPLETED), hồ sơ đã bị khóa Read-only vĩnh viễn và không thể xóa"))
                .when(medicalCheckupService).deleteCheckup(2L, "cg001");

        mockMvc.perform(delete("/api/medical-records/2")
                        .principal(mockPrincipal))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("GET /api/medical-records/by-appointment/{appointmentId}: Lấy phiếu tư vấn theo lịch hẹn thành công (200 OK)")
    void getCheckupByAppointment_Success() throws Exception {
        when(medicalCheckupService.getCheckupByAppointment(eq(100L), eq("cg001")))
                .thenReturn(sampleDetailResponse);

        mockMvc.perform(get("/api/medical-records/by-appointment/100")
                        .principal(mockPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.appointmentId").value(100L));
    }

    @Test
    @DisplayName("GET /api/medical-records/{id}: Lấy chi tiết phiếu tư vấn thành công (200 OK)")
    void getCheckupDetail_Success() throws Exception {
        when(medicalCheckupService.getCheckupDetail(eq(1L), eq("cg001"))).thenReturn(sampleDetailResponse);

        mockMvc.perform(get("/api/medical-records/1")
                        .principal(mockPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1L))
                .andExpect(jsonPath("$.data.checkupCode").value("PK2611040001"))
                .andExpect(jsonPath("$.data.checkupType").value("PSYCHOLOGICAL"));
    }

    @Test
    @DisplayName("GET /api/medical-records/{id}: Phiếu tư vấn không tồn tại -> 404 Not Found")
    void getCheckupDetail_NotFound() throws Exception {
        when(medicalCheckupService.getCheckupDetail(eq(999L), eq("cg001")))
                .thenThrow(new ResourceNotFoundException("Không tìm thấy phiếu tư vấn tâm lý với ID: 999"));

        mockMvc.perform(get("/api/medical-records/999")
                        .principal(mockPrincipal))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("GET /api/medical-records/{id}: Không có quyền truy cập -> 403 Forbidden")
    void getCheckupDetail_Forbidden() throws Exception {
        when(medicalCheckupService.getCheckupDetail(eq(1L), eq("cg001")))
                .thenThrow(new AccessDeniedException("Sinh viên chỉ được phép xem thông tin phiếu tư vấn tâm lý của chính mình"));

        mockMvc.perform(get("/api/medical-records/1")
                        .principal(mockPrincipal))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("POST /api/medical-records/{id}/transfer & GET /transfer/print: Lập và in Phiếu đề xuất khám chuyên sâu (201/200)")
    void createAndPrintTransferRecord_Success() throws Exception {
        TransferRecordResponse trRes = TransferRecordResponse.builder()
                .id(77L)
                .recordCode("CV2611180001")
                .checkupId(1L)
                .targetHospital("Bệnh viện Tâm thần TP.HCM")
                .transferReason("Cần đánh giá chuyên khoa tâm thần")
                .currentCondition("Lo âu mức nặng kéo dài")
                .build();
        sampleDetailResponse.setStatus("COMPLETED");
        sampleDetailResponse.setTransferRecord(trRes);

        when(medicalCheckupService.createTransferRecord(eq(1L), any(CreateTransferRecordRequest.class), eq("cg001")))
                .thenReturn(sampleDetailResponse);

        CreateTransferRecordRequest request = new CreateTransferRecordRequest(
                "Bệnh viện Tâm thần TP.HCM",
                "Cần đánh giá chuyên khoa tâm thần",
                "Lo âu mức nặng kéo dài",
                null
        );

        mockMvc.perform(post("/api/medical-records/1/transfer")
                        .principal(mockPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.transferRecord.recordCode").value("CV2611180001"))
                .andExpect(jsonPath("$.data.transferRecord.targetHospital").value("Bệnh viện Tâm thần TP.HCM"));

        TransferReferralPrintResponse printRes = new TransferReferralPrintResponse();
        printRes.setTransferId(77L);
        printRes.setRecordCode("CV2611180001");
        printRes.setCheckupId(1L);
        printRes.setCheckupCode("PK2611040001");
        printRes.setTargetHospital("Bệnh viện Tâm thần TP.HCM");
        printRes.setStudentName("Nguyễn Văn A");
        printRes.setStudentCode("24520001");

        when(medicalCheckupService.getTransferReferralPaper(1L, "cg001")).thenReturn(printRes);

        mockMvc.perform(get("/api/medical-records/1/transfer/print")
                        .principal(mockPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.recordCode").value("CV2611180001"))
                .andExpect(jsonPath("$.data.targetHospital").value("Bệnh viện Tâm thần TP.HCM"))
                .andExpect(jsonPath("$.data.readOnly").value(true));
    }

    @Test
    @DisplayName("POST & PUT /api/medical-records: Hỗ trợ JSON alias cho Phiếu tư vấn tâm lý")
    void psychologicalAliases_Success() throws Exception {
        MedicalCheckupDetailResponse psychRes = MedicalCheckupDetailResponse.builder()
                .id(11L)
                .checkupCode("PK2611210011")
                .checkupType("PSYCHOLOGICAL")
                .checkupTypeLabel("Tư vấn tâm lý")
                .timelineCategory("PSYCHOLOGICAL")
                .symptoms("Mất ngủ, lo âu trước kỳ thi")
                .diagnosisNotes("Căng thẳng học đường mức nhẹ")
                .treatmentSuggestions("Thực hành thở 4-7-8, nghỉ ngơi hợp lý")
                .status("COMPLETED")
                .completedAt(OffsetDateTime.now())
                .build();

        when(medicalCheckupService.createCheckup(any(CreateMedicalCheckupRequest.class), eq("cg001")))
                .thenReturn(psychRes);

        String psychPayload = """
                {
                  "appointmentId": 201,
                  "loaiPhieu": "PSYCHOLOGICAL",
                  "bieuHien": "Mất ngủ, lo âu trước kỳ thi",
                  "tomTatTuVan": "Căng thẳng học đường mức nhẹ",
                  "deXuatGiaiToa": "Thực hành thở 4-7-8, nghỉ ngơi hợp lý",
                  "trangThai": "COMPLETED"
                }
                """;

        mockMvc.perform(post("/api/medical-records")
                        .principal(mockPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(psychPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.checkupType").value("PSYCHOLOGICAL"))
                .andExpect(jsonPath("$.data.checkupTypeLabel").value("Tư vấn tâm lý"))
                .andExpect(jsonPath("$.data.timelineCategory").value("PSYCHOLOGICAL"))
                .andExpect(jsonPath("$.data.symptoms").value("Mất ngủ, lo âu trước kỳ thi"))
                .andExpect(jsonPath("$.data.diagnosisNotes").value("Căng thẳng học đường mức nhẹ"))
                .andExpect(jsonPath("$.data.treatmentSuggestions").value("Thực hành thở 4-7-8, nghỉ ngơi hợp lý"));

        ArgumentCaptor<CreateMedicalCheckupRequest> createCaptor = ArgumentCaptor.forClass(CreateMedicalCheckupRequest.class);
        verify(medicalCheckupService).createCheckup(createCaptor.capture(), eq("cg001"));
        assertThat(createCaptor.getValue().getCheckupType()).isEqualTo("PSYCHOLOGICAL");
        assertThat(createCaptor.getValue().getSymptoms()).isEqualTo("Mất ngủ, lo âu trước kỳ thi");
        assertThat(createCaptor.getValue().getDiagnosisNotes()).isEqualTo("Căng thẳng học đường mức nhẹ");
        assertThat(createCaptor.getValue().getTreatmentSuggestions()).isEqualTo("Thực hành thở 4-7-8, nghỉ ngơi hợp lý");
        assertThat(createCaptor.getValue().getStatus()).isEqualTo("COMPLETED");
    }

    @Test
    @DisplayName("Kiểm tra @PreAuthorize: GET mở cho BAN_QUAN_LY (Read-only), POST/PUT/DELETE chỉ cho NHAN_VIEN_Y_TE")
    void verifyPreAuthorizeAnnotations() throws NoSuchMethodException {
        String readExpr = "hasAnyRole('SINH_VIEN', 'NHAN_VIEN_Y_TE', 'BAN_QUAN_LY')";
        String doctorWriteExpr = "hasRole('NHAN_VIEN_Y_TE')";

        Method getByAppt = MedicalCheckupController.class.getMethod("getCheckupByAppointment", Long.class, Principal.class);
        Method getDetail = MedicalCheckupController.class.getMethod("getCheckupDetail", Long.class, Principal.class);
        Method getTransfer = MedicalCheckupController.class.getMethod("getTransferReferralPaper", Long.class, Principal.class);

        assertThat(getByAppt.getAnnotation(PreAuthorize.class).value()).isEqualTo(readExpr);
        assertThat(getDetail.getAnnotation(PreAuthorize.class).value()).isEqualTo(readExpr);
        assertThat(getTransfer.getAnnotation(PreAuthorize.class).value()).isEqualTo(readExpr);

        Method create = MedicalCheckupController.class.getMethod("createCheckup", CreateMedicalCheckupRequest.class, Principal.class);
        Method update = MedicalCheckupController.class.getMethod("updateCheckup", Long.class, UpdateMedicalCheckupRequest.class, Principal.class);
        Method complete = MedicalCheckupController.class.getMethod("completeCheckup", Long.class, Principal.class);
        Method delete = MedicalCheckupController.class.getMethod("deleteCheckup", Long.class, Principal.class);
        Method createTransfer = MedicalCheckupController.class.getMethod("createTransferRecord", Long.class, CreateTransferRecordRequest.class, Principal.class);

        assertThat(create.getAnnotation(PreAuthorize.class).value()).isEqualTo(doctorWriteExpr);
        assertThat(update.getAnnotation(PreAuthorize.class).value()).isEqualTo(doctorWriteExpr);
        assertThat(complete.getAnnotation(PreAuthorize.class).value()).isEqualTo(doctorWriteExpr);
        assertThat(delete.getAnnotation(PreAuthorize.class).value()).isEqualTo(doctorWriteExpr);
        assertThat(createTransfer.getAnnotation(PreAuthorize.class).value()).isEqualTo(doctorWriteExpr);
    }
}
