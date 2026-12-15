package com.unicare.presentation.controller;

import com.unicare.application.dto.request.SubmitDass21Request;
import com.unicare.application.dto.response.Dass21AiAnalysisResponse;
import com.unicare.application.dto.response.Dass21HistoryResponse;
import com.unicare.application.dto.response.Dass21OptionResponse;
import com.unicare.application.dto.response.Dass21QuestionResponse;
import com.unicare.application.dto.response.Dass21QuestionnaireResponse;
import com.unicare.application.dto.response.Dass21ResultResponse;
import com.unicare.application.dto.response.Dass21ScorePointResponse;
import com.unicare.application.service.Dass21Service;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.presentation.advice.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class Dass21ControllerTest {

    private MockMvc mockMvc;

    @Mock
    private Dass21Service dass21Service;

    @InjectMocks
    private Dass21Controller dass21Controller;

    private Principal studentPrincipal;
    private Dass21QuestionnaireResponse sampleQuestionnaire;
    private Dass21ResultResponse severeResult;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(dass21Controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        studentPrincipal = () -> "24520579";

        sampleQuestionnaire = Dass21QuestionnaireResponse.builder()
                .code("DASS-21")
                .title("Thang đánh giá Trầm cảm - Lo âu - Căng thẳng (DASS-21)")
                .totalQuestions(21)
                .minScorePerQuestion(0)
                .maxScorePerQuestion(3)
                .scoreMultiplier(2)
                .options(List.of(new Dass21OptionResponse(0, "Không đúng với tôi chút nào cả")))
                .questions(List.of(Dass21QuestionResponse.builder()
                        .questionNumber(1)
                        .index(0)
                        .content("Tôi thấy khó mà thoải mái được.")
                        .subscale("STRESS")
                        .subscaleLabel("Căng thẳng")
                        .build()))
                .build();

        severeResult = new Dass21ResultResponse();
        severeResult.setId(101L);
        severeResult.setStudentId(2L);
        severeResult.setStudentCode("24520579");
        severeResult.setStudentName("Tăng Chấn Hồng");
        severeResult.setTestDate(OffsetDateTime.parse("2026-11-28T14:00:00+07:00"));
        severeResult.setAnswers(Collections.nCopies(21, 1));
        severeResult.setDepressionScore(22);
        severeResult.setAnxietyScore(14);
        severeResult.setStressScore(18);
        severeResult.setTotalScore(54);
        severeResult.setDepressionLevel("Nặng");
        severeResult.setAnxietyLevel("Vừa");
        severeResult.setStressLevel("Nhẹ");
        severeResult.setOverallLevel("Nặng");
        severeResult.setOverallSeverityCode("SEVERE");
        severeResult.setAlertColor("ORANGE");
        severeResult.setCounselingRecommended(true);
        severeResult.setRecommendedActionLabel("Đăng ký lịch tư vấn tâm lý ngay");
        severeResult.setRecommendedActionPath("/lich-kham");
        severeResult.setRecommendedServiceType("TU_VAN_TAM_LY");
    }

    @Test
    @DisplayName("GET /api/mental-health/dass21 & /questions - Lấy bộ câu hỏi thành công (200) cho cả 3 vai trò")
    void getQuestionnaire_Responses() throws Exception {
        when(dass21Service.getQuestionnaire("24520579")).thenReturn(sampleQuestionnaire);

        mockMvc.perform(get("/api/mental-health/dass21")
                        .principal(studentPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Lấy bộ câu hỏi DASS-21 thành công"))
                .andExpect(jsonPath("$.data.code").value("DASS-21"))
                .andExpect(jsonPath("$.data.totalQuestions").value(21))
                .andExpect(jsonPath("$.data.questions[0].questionNumber").value(1));

        mockMvc.perform(get("/api/mental-health/dass21/questions")
                        .principal(studentPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.code").value("DASS-21"));

        when(dass21Service.getQuestionnaire("admin")).thenReturn(sampleQuestionnaire);
        mockMvc.perform(get("/api/mental-health/dass21")
                        .principal(() -> "admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.code").value("DASS-21"));
    }

    @Test
    @DisplayName("POST /api/mental-health/dass21 - Nộp bài thành công (201 Created) và trả 400/403 khi lỗi")
    void submitAssessment_Responses() throws Exception {
        String validJson = """
                {
                  "answers": [1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1]
                }
                """;

        when(dass21Service.submitAssessment(any(SubmitDass21Request.class), eq("24520579")))
                .thenReturn(severeResult);

        mockMvc.perform(post("/api/mental-health/dass21")
                        .principal(studentPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Hoàn thành bài đánh giá DASS-21 thành công"))
                .andExpect(jsonPath("$.data.id").value(101))
                .andExpect(jsonPath("$.data.depressionScore").value(22))
                .andExpect(jsonPath("$.data.depressionLevel").value("Nặng"))
                .andExpect(jsonPath("$.data.overallLevel").value("Nặng"))
                .andExpect(jsonPath("$.data.counselingRecommended").value(true))
                .andExpect(jsonPath("$.data.recommendedActionLabel").value("Đăng ký lịch tư vấn tâm lý ngay"))
                .andExpect(jsonPath("$.data.recommendedActionPath").value("/lich-kham"));

        when(dass21Service.submitAssessment(any(SubmitDass21Request.class), eq("24520579")))
                .thenThrow(new BadRequestException("Vui lòng trả lời đầy đủ 21 câu hỏi DASS-21"));
        mockMvc.perform(post("/api/mental-health/dass21")
                        .principal(studentPrincipal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\": [0, 1]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("GET /api/mental-health/dass21/history & /{id} - Lấy lịch sử, chi tiết và chặn IDOR")
    void getHistoryAndDetail_Responses() throws Exception {
        Dass21ScorePointResponse point = new Dass21ScorePointResponse();
        point.setId(101L);
        point.setDepressionScore(22);
        point.setTotalScore(54);

        Dass21HistoryResponse history = Dass21HistoryResponse.builder()
                .totalTests(1)
                .latestResult(severeResult)
                .scoreTrend(List.of(point))
                .results(List.of(severeResult))
                .build();

        when(dass21Service.getMyHistory("24520579", null, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 28)))
                .thenReturn(history);

        mockMvc.perform(get("/api/mental-health/dass21/history")
                        .param("fromDate", "2026-11-01")
                        .param("toDate", "2026-11-28")
                        .principal(studentPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalTests").value(1))
                .andExpect(jsonPath("$.data.latestResult.overallLevel").value("Nặng"))
                .andExpect(jsonPath("$.data.scoreTrend[0].totalScore").value(54));

        // Chặn parameter pollution giữa studentId và student_id
        mockMvc.perform(get("/api/mental-health/dass21/results")
                        .param("studentId", "2")
                        .param("student_id", "99")
                        .principal(studentPrincipal))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
        verify(dass21Service, never()).getMyHistory(eq("24520579"), eq(2L), any(), any());

        // Chi tiết theo ID và 404
        when(dass21Service.getMyResultById(101L, "24520579")).thenReturn(severeResult);
        mockMvc.perform(get("/api/mental-health/dass21/101")
                        .principal(studentPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(101))
                .andExpect(jsonPath("$.data.counselingRecommended").value(true));

        when(dass21Service.getMyResultById(999L, "24520579"))
                .thenThrow(new ResourceNotFoundException("Không tìm thấy kết quả DASS-21 với mã ID: 999"));
        mockMvc.perform(get("/api/mental-health/dass21/results/999")
                        .principal(studentPrincipal))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));

        // Phòng CTSV xem lịch sử DASS-21 của sinh viên theo studentId
        when(dass21Service.getMyHistory("admin", 2L, null, null)).thenReturn(history);
        mockMvc.perform(get("/api/mental-health/dass21/students/2")
                        .principal(() -> "admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalTests").value(1));
    }

    @Test
    @DisplayName("Kiểm tra @PreAuthorize trên các endpoint của Dass21Controller")
    void verifyPreAuthorizeAnnotations() throws NoSuchMethodException {
        Method getQuestions = Dass21Controller.class.getMethod("getQuestionnaire", Principal.class);
        assertThat(getQuestions.getAnnotation(PreAuthorize.class).value())
                .isEqualTo("hasAnyRole('SINH_VIEN', 'NHAN_VIEN_Y_TE', 'BAN_QUAN_LY')");

        Method submit = Dass21Controller.class.getMethod("submitAssessment", SubmitDass21Request.class, Principal.class);
        assertThat(submit.getAnnotation(PreAuthorize.class).value())
                .isEqualTo("hasRole('SINH_VIEN')");

        Method history = Dass21Controller.class.getMethod(
                "getMyHistory", LocalDate.class, LocalDate.class, Long.class, Long.class, Principal.class);
        assertThat(history.getAnnotation(PreAuthorize.class).value())
                .isEqualTo("hasAnyRole('SINH_VIEN', 'NHAN_VIEN_Y_TE', 'BAN_QUAN_LY')");

        Method studentHistory = Dass21Controller.class.getMethod(
                "getStudentHistory", Long.class, LocalDate.class, LocalDate.class, Principal.class);
        assertThat(studentHistory.getAnnotation(PreAuthorize.class).value())
                .isEqualTo("hasAnyRole('NHAN_VIEN_Y_TE', 'BAN_QUAN_LY')");

        Method detail = Dass21Controller.class.getMethod("getMyResultById", Long.class, Principal.class);
        assertThat(detail.getAnnotation(PreAuthorize.class).value())
                .isEqualTo("hasAnyRole('SINH_VIEN', 'NHAN_VIEN_Y_TE', 'BAN_QUAN_LY')");

        Method reanalyze = Dass21Controller.class.getMethod("reanalyzeResult", Long.class, Principal.class);
        assertThat(reanalyze.getAnnotation(PreAuthorize.class).value())
                .isEqualTo("hasRole('SINH_VIEN')");
    }

    @Test
    @DisplayName("POST /api/mental-health/dass21/{id}/reanalyze - Phân tích lại bằng AI thành công (200 OK)")
    void reanalyzeResult_Success() throws Exception {
        Dass21AiAnalysisResponse ai = Dass21AiAnalysisResponse.builder()
                .id(12L)
                .overview("Tổng quan AI")
                .emotionalTrend("Xu hướng")
                .selfCareAdvice("Lời khuyên")
                .recommendationLevel("URGENT")
                .isFallback(false)
                .build();
        severeResult.setAiAnalysis(ai);

        when(dass21Service.reanalyzeResult(101L, "24520579")).thenReturn(severeResult);

        mockMvc.perform(post("/api/mental-health/dass21/101/reanalyze")
                        .principal(studentPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.aiAnalysis.recommendationLevel").value("URGENT"))
                .andExpect(jsonPath("$.data.aiAnalysis.isFallback").value(false))
                .andExpect(jsonPath("$.data.aiAnalysis.expertBrief").doesNotExist())
                .andExpect(jsonPath("$.data.aiAnalysis.riskFlags").doesNotExist())
                .andExpect(jsonPath("$.data.aiAnalysis.suggestedQuestions").doesNotExist());
    }
}
