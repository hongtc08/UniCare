package com.unicare.application.service;

import com.unicare.application.dto.request.Dass21AnswerItemRequest;
import com.unicare.application.dto.request.SubmitDass21Request;
import com.unicare.application.dto.response.Dass21AiAnalysisResponse;
import com.unicare.application.dto.response.Dass21HistoryResponse;
import com.unicare.application.dto.response.Dass21QuestionResponse;
import com.unicare.application.dto.response.Dass21QuestionnaireResponse;
import com.unicare.application.dto.response.Dass21ResultResponse;
import com.unicare.application.dto.response.Dass21ScorePointResponse;
import com.unicare.application.service.impl.Dass21ServiceImpl;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.Dass21Result;
import com.unicare.domain.entity.Student;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Dass21Severity;
import com.unicare.domain.enums.Dass21Subscale;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.UserStatus;
import com.unicare.domain.repository.Dass21ResultRepository;
import com.unicare.domain.repository.StudentRepository;
import com.unicare.domain.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class Dass21ServiceImplTest {

    @Mock
    private Dass21ResultRepository dass21ResultRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private UserRepository userRepository;

    private Dass21ServiceImpl dass21Service;

    private User studentUser;
    private User otherStudentUser;
    private User doctorUser;
    private User adminUser;
    private Student studentEntity;
    private Student otherStudentEntity;

    private Clock fixedClock;

    @BeforeEach
    void setUp() {
        // 2026-11-28 14:00:00+07:00
        fixedClock = Clock.fixed(Instant.parse("2026-11-28T07:00:00Z"), Dass21ServiceImpl.VIETNAM_ZONE);
        dass21Service = new Dass21ServiceImpl(dass21ResultRepository, studentRepository, userRepository, fixedClock);

        studentUser = new User("24520579", "pwd", "Tăng Chấn Hồng", Role.SINH_VIEN, UserStatus.ACTIVE);
        studentUser.setId(2L);

        otherStudentUser = new User("24520999", "pwd", "Nguyễn Văn Khác", Role.SINH_VIEN, UserStatus.ACTIVE);
        otherStudentUser.setId(5L);

        doctorUser = new User("CG001", "pwd", "ThS. Tâm Lý", Role.NHAN_VIEN_Y_TE, UserStatus.ACTIVE);
        doctorUser.setId(3L);

        adminUser = new User("admin", "pwd", "Ban Quản Lý", Role.BAN_QUAN_LY, UserStatus.ACTIVE);
        adminUser.setId(1L);

        studentEntity = Student.builder()
                .id(2L)
                .user(studentUser)
                .studentCode("24520579")
                .build();

        otherStudentEntity = Student.builder()
                .id(5L)
                .user(otherStudentUser)
                .studentCode("24520999")
                .build();

        lenient().when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(dass21ResultRepository.save(any(Dass21Result.class))).thenAnswer(inv -> {
            Dass21Result entity = inv.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(101L);
            }
            return entity;
        });
    }

    private List<Integer> buildAnswers(int depScoreRaw, int anxScoreRaw, int strScoreRaw) {
        List<Integer> list = new ArrayList<>(Collections.nCopies(21, 0));
        distributeRawScore(list, Dass21Subscale.DEPRESSION.getQuestionNumbers(), depScoreRaw);
        distributeRawScore(list, Dass21Subscale.ANXIETY.getQuestionNumbers(), anxScoreRaw);
        distributeRawScore(list, Dass21Subscale.STRESS.getQuestionNumbers(), strScoreRaw);
        return list;
    }

    private void distributeRawScore(List<Integer> list, List<Integer> questionNumbers, int rawTotal) {
        int remaining = rawTotal;
        for (int q : questionNumbers) {
            int val = Math.min(3, remaining);
            list.set(q - 1, val);
            remaining -= val;
        }
    }

    @Test
    @DisplayName("GET bộ câu hỏi DASS-21 - Trả đúng 21 câu hỏi chuẩn, 4 lựa chọn 0-3 cho cả 3 vai trò")
    void getQuestionnaire_SuccessAndRbac() {
        when(userRepository.findByUsername("24520579")).thenReturn(Optional.of(studentUser));
        Dass21QuestionnaireResponse res = dass21Service.getQuestionnaire("24520579");

        assertThat(res.getCode()).isEqualTo("DASS-21");
        assertThat(res.getTotalQuestions()).isEqualTo(21);
        assertThat(res.getMinScorePerQuestion()).isZero();
        assertThat(res.getMaxScorePerQuestion()).isEqualTo(3);
        assertThat(res.getScoreMultiplier()).isEqualTo(2);
        assertThat(res.getOptions()).hasSize(4);
        assertThat(res.getQuestions()).hasSize(21);

        List<Integer> depQuestions = res.getQuestions().stream()
                .filter(q -> "DEPRESSION".equals(q.getSubscale()))
                .map(Dass21QuestionResponse::getQuestionNumber)
                .toList();
        List<Integer> anxQuestions = res.getQuestions().stream()
                .filter(q -> "ANXIETY".equals(q.getSubscale()))
                .map(Dass21QuestionResponse::getQuestionNumber)
                .toList();
        List<Integer> strQuestions = res.getQuestions().stream()
                .filter(q -> "STRESS".equals(q.getSubscale()))
                .map(Dass21QuestionResponse::getQuestionNumber)
                .toList();

        assertThat(depQuestions).containsExactly(3, 5, 10, 13, 16, 17, 21);
        assertThat(anxQuestions).containsExactly(2, 4, 7, 9, 15, 19, 20);
        assertThat(strQuestions).containsExactly(1, 6, 8, 11, 12, 14, 18);

        when(userRepository.findByUsername("CG001")).thenReturn(Optional.of(doctorUser));
        assertThat(dass21Service.getQuestionnaire("CG001").getQuestions()).hasSize(21);

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(adminUser));
        assertThat(dass21Service.getQuestionnaire("admin").getQuestions()).hasSize(21);

        assertThatThrownBy(() -> dass21Service.getQuestionnaire(null))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> dass21Service.getQuestionnaire("  "))
                .isInstanceOf(AccessDeniedException.class);

        when(userRepository.findByUsername("unknown")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> dass21Service.getQuestionnaire("unknown"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Phân loại chính xác 5 mức độ DASS-21 theo đúng ngưỡng biên UC-04 và enum helpers")
    void subscaleThresholdsAndSeverityHelpers() {
        // Trầm cảm: 0-9 Bình thường, 10-13 Nhẹ, 14-20 Vừa, 21-27 Nặng, >=28 Rất nặng
        assertThat(Dass21Subscale.DEPRESSION.classify(0)).isEqualTo(Dass21Severity.NORMAL);
        assertThat(Dass21Subscale.DEPRESSION.classify(9)).isEqualTo(Dass21Severity.NORMAL);
        assertThat(Dass21Subscale.DEPRESSION.classify(10)).isEqualTo(Dass21Severity.MILD);
        assertThat(Dass21Subscale.DEPRESSION.classify(13)).isEqualTo(Dass21Severity.MILD);
        assertThat(Dass21Subscale.DEPRESSION.classify(14)).isEqualTo(Dass21Severity.MODERATE);
        assertThat(Dass21Subscale.DEPRESSION.classify(20)).isEqualTo(Dass21Severity.MODERATE);
        assertThat(Dass21Subscale.DEPRESSION.classify(21)).isEqualTo(Dass21Severity.SEVERE);
        assertThat(Dass21Subscale.DEPRESSION.classify(27)).isEqualTo(Dass21Severity.SEVERE);
        assertThat(Dass21Subscale.DEPRESSION.classify(28)).isEqualTo(Dass21Severity.EXTREMELY_SEVERE);
        assertThat(Dass21Subscale.DEPRESSION.classify(42)).isEqualTo(Dass21Severity.EXTREMELY_SEVERE);

        // Lo âu: 0-7 Bình thường, 8-9 Nhẹ, 10-14 Vừa, 15-19 Nặng, >=20 Rất nặng
        assertThat(Dass21Subscale.ANXIETY.classify(0)).isEqualTo(Dass21Severity.NORMAL);
        assertThat(Dass21Subscale.ANXIETY.classify(7)).isEqualTo(Dass21Severity.NORMAL);
        assertThat(Dass21Subscale.ANXIETY.classify(8)).isEqualTo(Dass21Severity.MILD);
        assertThat(Dass21Subscale.ANXIETY.classify(9)).isEqualTo(Dass21Severity.MILD);
        assertThat(Dass21Subscale.ANXIETY.classify(10)).isEqualTo(Dass21Severity.MODERATE);
        assertThat(Dass21Subscale.ANXIETY.classify(14)).isEqualTo(Dass21Severity.MODERATE);
        assertThat(Dass21Subscale.ANXIETY.classify(15)).isEqualTo(Dass21Severity.SEVERE);
        assertThat(Dass21Subscale.ANXIETY.classify(19)).isEqualTo(Dass21Severity.SEVERE);
        assertThat(Dass21Subscale.ANXIETY.classify(20)).isEqualTo(Dass21Severity.EXTREMELY_SEVERE);
        assertThat(Dass21Subscale.ANXIETY.classify(42)).isEqualTo(Dass21Severity.EXTREMELY_SEVERE);

        // Căng thẳng: 0-14 Bình thường, 15-18 Nhẹ, 19-25 Vừa, 26-33 Nặng, >=34 Rất nặng
        assertThat(Dass21Subscale.STRESS.classify(0)).isEqualTo(Dass21Severity.NORMAL);
        assertThat(Dass21Subscale.STRESS.classify(14)).isEqualTo(Dass21Severity.NORMAL);
        assertThat(Dass21Subscale.STRESS.classify(15)).isEqualTo(Dass21Severity.MILD);
        assertThat(Dass21Subscale.STRESS.classify(18)).isEqualTo(Dass21Severity.MILD);
        assertThat(Dass21Subscale.STRESS.classify(19)).isEqualTo(Dass21Severity.MODERATE);
        assertThat(Dass21Subscale.STRESS.classify(25)).isEqualTo(Dass21Severity.MODERATE);
        assertThat(Dass21Subscale.STRESS.classify(26)).isEqualTo(Dass21Severity.SEVERE);
        assertThat(Dass21Subscale.STRESS.classify(33)).isEqualTo(Dass21Severity.SEVERE);
        assertThat(Dass21Subscale.STRESS.classify(34)).isEqualTo(Dass21Severity.EXTREMELY_SEVERE);
        assertThat(Dass21Subscale.STRESS.classify(42)).isEqualTo(Dass21Severity.EXTREMELY_SEVERE);

        assertThatThrownBy(() -> Dass21Subscale.DEPRESSION.classify(-1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Dass21Subscale.DEPRESSION.calculateScore(List.of(0, 1)))
                .isInstanceOf(IllegalArgumentException.class);
        List<Integer> invalidItemList = new ArrayList<>(Collections.nCopies(21, 0));
        invalidItemList.set(2, 4); // Q3 belongs to DEPRESSION
        assertThatThrownBy(() -> Dass21Subscale.DEPRESSION.calculateScore(invalidItemList))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(Dass21Severity.fromLabelOrCode(null)).isEmpty();
        assertThat(Dass21Severity.fromLabelOrCode("   ")).isEmpty();
        assertThat(Dass21Severity.fromLabelOrCode("UNKNOWN")).isEmpty();
        assertThat(Dass21Severity.fromLabelOrCode("rất nặng")).contains(Dass21Severity.EXTREMELY_SEVERE);
        assertThat(Dass21Severity.fromLabelOrCode("SEVERE")).contains(Dass21Severity.SEVERE);
        assertThat(Dass21Severity.maxOf((Dass21Severity[]) null)).isEqualTo(Dass21Severity.NORMAL);
        assertThat(Dass21Severity.maxOf(Dass21Severity.MILD, null, Dass21Severity.SEVERE))
                .isEqualTo(Dass21Severity.SEVERE);
        assertThat(Dass21Subscale.STRESS.buildSubscaleAdvice(null)).contains("Bình thường");
        assertThat(Dass21Subscale.STRESS.getNormalMax()).isEqualTo(14);
        assertThat(Dass21Subscale.STRESS.getMildMax()).isEqualTo(18);
        assertThat(Dass21Subscale.STRESS.getModerateMax()).isEqualTo(25);
        assertThat(Dass21Subscale.STRESS.getSevereMax()).isEqualTo(33);
    }

    @Test
    @DisplayName("POST /api/mental-health/dass21 - Chấm điểm x2 và gợi ý hành động cho đủ 5 mức độ")
    void submitAssessment_AllFiveSeverityLevels_AndAutoCreateStudent() {
        when(userRepository.findByUsername("24520579")).thenReturn(Optional.of(studentUser));
        when(studentRepository.findById(2L)).thenReturn(Optional.empty());

        // 1. Bình thường (raw 4/3/6 -> x2: 8/6/12) + tự tạo Student
        SubmitDass21Request normalReq = SubmitDass21Request.builder()
                .answers(buildAnswers(4, 3, 6))
                .build();
        Dass21ResultResponse normalRes = dass21Service.submitAssessment(normalReq, "24520579");
        assertThat(normalRes.getDepressionScore()).isEqualTo(8);
        assertThat(normalRes.getAnxietyScore()).isEqualTo(6);
        assertThat(normalRes.getStressScore()).isEqualTo(12);
        assertThat(normalRes.getTotalScore()).isEqualTo(26);
        assertThat(normalRes.getDepressionLevel()).isEqualTo("Bình thường");
        assertThat(normalRes.getAnxietyLevel()).isEqualTo("Bình thường");
        assertThat(normalRes.getStressLevel()).isEqualTo("Bình thường");
        assertThat(normalRes.getOverallLevel()).isEqualTo("Bình thường");
        assertThat(normalRes.getAlertColor()).isEqualTo("GREEN");
        assertThat(normalRes.isCounselingRecommended()).isFalse();
        assertThat(normalRes.getRecommendedActionPath()).isEqualTo("/mental-health");
        assertThat(normalRes.getRecommendedServiceType()).isNull();
        verify(studentRepository).save(any(Student.class));

        when(studentRepository.findById(2L)).thenReturn(Optional.of(studentEntity));

        // 2. Nhẹ (raw 5/4/8 -> x2: 10/8/16)
        Dass21ResultResponse mildRes = dass21Service.submitAssessment(
                SubmitDass21Request.builder().answers(buildAnswers(5, 4, 8)).build(), "24520579");
        assertThat(mildRes.getOverallLevel()).isEqualTo("Nhẹ");
        assertThat(mildRes.getAlertColor()).isEqualTo("BLUE");
        assertThat(mildRes.isCounselingRecommended()).isFalse();
        assertThat(mildRes.getRecommendedActionPath()).isEqualTo("/health-knowledge");
        assertThat(mildRes.getRecommendation()).contains("Cẩm nang sức khỏe");

        // 3. Vừa (raw 8/6/11 -> x2: 16/12/22)
        Dass21ResultResponse moderateRes = dass21Service.submitAssessment(
                SubmitDass21Request.builder().answers(buildAnswers(8, 6, 11)).build(), "24520579");
        assertThat(moderateRes.getOverallLevel()).isEqualTo("Vừa");
        assertThat(moderateRes.getAlertColor()).isEqualTo("YELLOW");
        assertThat(moderateRes.isCounselingRecommended()).isFalse();
        assertThat(moderateRes.getRecommendedActionPath()).isEqualTo("/lich-kham");
        assertThat(moderateRes.getRecommendedServiceType()).isEqualTo("TU_VAN_TAM_LY");

        // 4. Nặng (Lo âu raw 8 -> x2 = 16 Nặng; Trầm cảm 12 Vừa; Căng thẳng 16 Nhẹ)
        Dass21ResultResponse severeRes = dass21Service.submitAssessment(
                SubmitDass21Request.builder().answers(buildAnswers(6, 8, 8)).build(), "24520579");
        assertThat(severeRes.getAnxietyScore()).isEqualTo(16);
        assertThat(severeRes.getAnxietyLevel()).isEqualTo("Nặng");
        assertThat(severeRes.getOverallLevel()).isEqualTo("Nặng");
        assertThat(severeRes.getAlertColor()).isEqualTo("ORANGE");
        assertThat(severeRes.isCounselingRecommended()).isTrue();
        assertThat(severeRes.getRecommendedActionLabel()).isEqualTo("Đăng ký lịch tư vấn tâm lý ngay");
        assertThat(severeRes.getRecommendedActionPath()).isEqualTo("/lich-kham");
        assertThat(severeRes.getRecommendedServiceType()).isEqualTo("TU_VAN_TAM_LY");
        assertThat(severeRes.getRecommendation()).contains("Lo âu").contains("đặt lịch tư vấn tâm lý ngay");

        // 5. Rất nặng (Trầm cảm raw 14 -> x2 = 28 Rất nặng, kèm responses format & UTC testDate)
        List<Integer> rawExtremelySevere = buildAnswers(14, 10, 17);
        List<Dass21AnswerItemRequest> items = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            items.add(new Dass21AnswerItemRequest(i + 1, rawExtremelySevere.get(i)));
        }
        SubmitDass21Request extremelySevereReq = SubmitDass21Request.builder()
                .responses(items)
                .testDate(OffsetDateTime.of(2026, 11, 28, 6, 0, 0, 0, ZoneOffset.UTC))
                .build();
        Dass21ResultResponse extRes = dass21Service.submitAssessment(extremelySevereReq, "24520579");
        assertThat(extRes.getDepressionScore()).isEqualTo(28);
        assertThat(extRes.getAnxietyScore()).isEqualTo(20);
        assertThat(extRes.getStressScore()).isEqualTo(34);
        assertThat(extRes.getOverallLevel()).isEqualTo("Rất nặng");
        assertThat(extRes.getAlertColor()).isEqualTo("RED");
        assertThat(extRes.isCounselingRecommended()).isTrue();
        assertThat(extRes.getRecommendedActionLabel()).isEqualTo("Đăng ký lịch tư vấn tâm lý ngay");
        assertThat(extRes.getTestDate().getOffset()).isEqualTo(ZoneOffset.ofHours(7));
        assertThat(extRes.getDisclaimer()).contains("sàng lọc");
    }

    @Test
    @DisplayName("POST /api/mental-health/dass21 - Validate chặt 21 câu hỏi, điểm 0-3, thời gian tương lai và RBAC")
    void submitAssessment_ValidationAndAuthorizationErrors() {
        assertThatThrownBy(() -> dass21Service.submitAssessment(null, "24520579"))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> dass21Service.submitAssessment(new SubmitDass21Request(), "24520579"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("21 câu hỏi");

        // Thiếu số lượng câu (< 21)
        assertThatThrownBy(() -> dass21Service.submitAssessment(
                SubmitDass21Request.builder().answers(List.of(0, 1, 2)).build(), "24520579"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("3/21");

        // Thừa số lượng câu (> 21)
        assertThatThrownBy(() -> dass21Service.submitAssessment(
                SubmitDass21Request.builder().answers(Collections.nCopies(22, 1)).build(), "24520579"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("22 câu");

        // Đủ 21 phần tử nhưng có câu null
        List<Integer> missingQ4AndQ21 = new ArrayList<>(Collections.nCopies(21, 1));
        missingQ4AndQ21.set(3, null);
        missingQ4AndQ21.set(20, null);
        assertThatThrownBy(() -> dass21Service.submitAssessment(
                SubmitDass21Request.builder().answers(missingQ4AndQ21).build(), "24520579"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("4, 21");

        // Điểm ngoài phạm vi 0..3
        List<Integer> outOfRange = new ArrayList<>(Collections.nCopies(21, 1));
        outOfRange.set(0, -1);
        outOfRange.set(9, 4);
        assertThatThrownBy(() -> dass21Service.submitAssessment(
                SubmitDass21Request.builder().answers(outOfRange).build(), "24520579"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("1, 10");

        // Format responses sai: null item, questionNumber ngoài 1..21, trùng lặp
        assertThatThrownBy(() -> dass21Service.submitAssessment(
                SubmitDass21Request.builder().responses(Collections.singletonList(null)).build(), "24520579"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> dass21Service.submitAssessment(
                SubmitDass21Request.builder().responses(List.of(new Dass21AnswerItemRequest(22, 1))).build(), "24520579"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> dass21Service.submitAssessment(
                SubmitDass21Request.builder().responses(List.of(
                        new Dass21AnswerItemRequest(1, 1),
                        new Dass21AnswerItemRequest(1, 2)
                )).build(), "24520579"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("trùng lặp");

        // RBAC & Thời điểm tương lai
        SubmitDass21Request validReq = SubmitDass21Request.builder()
                .answers(Collections.nCopies(21, 0))
                .build();

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(adminUser));
        assertThatThrownBy(() -> dass21Service.submitAssessment(validReq, "admin"))
                .isInstanceOf(AccessDeniedException.class);

        when(userRepository.findByUsername("CG001")).thenReturn(Optional.of(doctorUser));
        assertThatThrownBy(() -> dass21Service.submitAssessment(validReq, "CG001"))
                .isInstanceOf(AccessDeniedException.class);

        when(userRepository.findByUsername("24520579")).thenReturn(Optional.of(studentUser));
        SubmitDass21Request futureReq = SubmitDass21Request.builder()
                .answers(Collections.nCopies(21, 0))
                .testDate(OffsetDateTime.parse("2026-11-28T14:10:00+07:00"))
                .build();
        assertThatThrownBy(() -> dass21Service.submitAssessment(futureReq, "24520579"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("tương lai");
        verify(dass21ResultRepository, never()).save(any(Dass21Result.class));
    }

    @Test
    @DisplayName("GET lịch sử và chi tiết DASS-21 - Sắp xếp ASC/DESC, lọc ngày, chặn IDOR và kiểm tra edge cases")
    void getMyHistoryAndGetById_SuccessAndSecurity() {
        Dass21Result older = Dass21Result.builder()
                .id(101L)
                .student(studentEntity)
                .testDate(OffsetDateTime.parse("2026-11-10T09:00:00+07:00"))
                .answers(Collections.nCopies(21, 1))
                .depressionScore(14)
                .anxietyScore(10)
                .stressScore(16)
                .depressionLevel("Vừa")
                .anxietyLevel("Vừa")
                .stressLevel("Nhẹ")
                .build();
        Dass21Result newer = Dass21Result.builder()
                .id(102L)
                .student(studentEntity)
                .testDate(OffsetDateTime.parse("2026-11-28T10:00:00+07:00"))
                .answers(Collections.nCopies(21, 0))
                .depressionScore(4)
                .anxietyScore(2)
                .stressScore(6)
                .depressionLevel("Bình thường")
                .anxietyLevel("Bình thường")
                .stressLevel("Bình thường")
                .build();

        when(userRepository.findByUsername("24520579")).thenReturn(Optional.of(studentUser));
        when(dass21ResultRepository.findByStudentIdWithStudentOrderByTestDateDesc(2L))
                .thenReturn(List.of(newer, older));

        Dass21HistoryResponse history = dass21Service.getMyHistory("24520579", 2L, null, null);
        assertThat(history.getTotalTests()).isEqualTo(2);
        assertThat(history.getLatestResult().getId()).isEqualTo(102L);
        assertThat(history.getResults()).extracting(Dass21ResultResponse::getId).containsExactly(102L, 101L);
        assertThat(history.getScoreTrend()).extracting(Dass21ScorePointResponse::getId).containsExactly(101L, 102L);

        // Lọc theo khoảng ngày và trường hợp rỗng
        when(dass21ResultRepository.findByStudentIdAndTestDateRange(
                eq(2L),
                eq(OffsetDateTime.parse("2026-11-01T00:00:00+07:00")),
                eq(OffsetDateTime.parse("2026-11-29T00:00:00+07:00"))
        )).thenReturn(null);
        Dass21HistoryResponse emptyRange = dass21Service.getMyHistory(
                "24520579", null, LocalDate.of(2026, 11, 1), null);
        assertThat(emptyRange.getTotalTests()).isZero();
        assertThat(emptyRange.getLatestResult()).isNull();
        assertThat(emptyRange.getScoreTrend()).isEmpty();

        // Lỗi ngày & IDOR
        assertThatThrownBy(() -> dass21Service.getMyHistory("24520579", 99L, null, null))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> dass21Service.getMyHistory(
                "24520579", null, LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 10)))
                .isInstanceOf(BadRequestException.class);

        // Chi tiết theo ID: Sinh viên không được thấy expertBrief/riskFlags/suggestedQuestions; Chuyên gia & CTSV thấy đầy đủ
        older.setAiAnalysis(com.unicare.domain.entity.Dass21AiAnalysis.builder()
                .id(55L)
                .dass21Result(older)
                .overview("Tổng quan")
                .emotionalTrend("Xu hướng")
                .selfCareAdvice("Lời khuyên")
                .recommendationLevel("RECOMMENDED")
                .isFallback(false)
                .expertBrief("[\"Tóm tắt chuyên môn\"]")
                .riskFlags("[\"Cờ rủi ro mẫu\"]")
                .suggestedQuestions("[\"Câu hỏi gợi mở?\"]")
                .build());
        when(dass21ResultRepository.findByIdWithStudent(101L)).thenReturn(Optional.of(older));
        Dass21ResultResponse detail = dass21Service.getMyResultById(101L, "24520579");
        assertThat(detail.getId()).isEqualTo(101L);
        assertThat(detail.getOverallLevel()).isEqualTo("Vừa");
        assertThat(detail.getAiAnalysis().getExpertBrief()).isNull();
        assertThat(detail.getAiAnalysis().getRiskFlags()).isNull();
        assertThat(detail.getAiAnalysis().getSuggestedQuestions()).isNull();

        when(userRepository.findByUsername("CG001")).thenReturn(Optional.of(doctorUser));
        Dass21ResultResponse doctorDetail = dass21Service.getMyResultById(101L, "CG001");
        assertThat(doctorDetail.getAiAnalysis().getExpertBrief()).containsExactly("Tóm tắt chuyên môn");
        assertThat(doctorDetail.getAiAnalysis().getRiskFlags()).containsExactly("Cờ rủi ro mẫu");
        assertThat(doctorDetail.getAiAnalysis().getSuggestedQuestions()).containsExactly("Câu hỏi gợi mở?");

        // Phòng CTSV (BAN_QUAN_LY) xem lịch sử và chi tiết DASS-21 Read-only (bắt buộc studentId khi xem lịch sử)
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(adminUser));
        when(userRepository.findById(2L)).thenReturn(Optional.of(studentUser));
        assertThatThrownBy(() -> dass21Service.getMyHistory("admin", null, null, null))
                .isInstanceOf(BadRequestException.class);
        Dass21HistoryResponse adminHistory = dass21Service.getMyHistory("admin", 2L, null, null);
        assertThat(adminHistory.getTotalTests()).isEqualTo(2);
        Dass21ResultResponse adminDetail = dass21Service.getMyResultById(101L, "admin");
        assertThat(adminDetail.getId()).isEqualTo(101L);
        assertThat(adminDetail.getAiAnalysis().getExpertBrief()).containsExactly("Tóm tắt chuyên môn");
        when(userRepository.findById(1L)).thenReturn(Optional.of(adminUser));
        assertThatThrownBy(() -> dass21Service.getMyHistory("admin", 1L, null, null))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> dass21Service.reanalyzeResult(101L, "admin"))
                .isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() -> dass21Service.getMyResultById(null, "24520579"))
                .isInstanceOf(BadRequestException.class);
        when(dass21ResultRepository.findByIdWithStudent(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> dass21Service.getMyResultById(999L, "24520579"))
                .isInstanceOf(ResourceNotFoundException.class);

        Dass21Result otherStudentResult = Dass21Result.builder().id(200L).student(otherStudentEntity).build();
        when(dass21ResultRepository.findByIdWithStudent(200L)).thenReturn(Optional.of(otherStudentResult));
        assertThatThrownBy(() -> dass21Service.getMyResultById(200L, "24520579"))
                .isInstanceOf(AccessDeniedException.class);

        // Constructor 3 tham số + fromEntity edge cases
        Dass21ServiceImpl defaultClockService = new Dass21ServiceImpl(
                dass21ResultRepository, studentRepository, userRepository);
        assertThat(defaultClockService).isNotNull();
        assertThat(Dass21ResultResponse.fromEntity(null)).isNull();
    }

    @Test
    @DisplayName("submitAssessment gọi AiAnalysisService bên ngoài transaction & reanalyzeResult cập nhật aiAnalysis")
    void submitAndReanalyze_CallsAiAnalysisService() {
        AiAnalysisService mockAiService = org.mockito.Mockito.mock(AiAnalysisService.class);
        Dass21ServiceImpl aiEnabledService = new Dass21ServiceImpl(
                dass21ResultRepository, studentRepository, userRepository,
                mockAiService, (org.springframework.transaction.support.TransactionTemplate) null, fixedClock
        );

        Dass21AiAnalysisResponse aiDto = Dass21AiAnalysisResponse.builder()
                .id(77L)
                .overview("Tổng quan AI")
                .emotionalTrend("Xu hướng ổn định")
                .selfCareAdvice("Ngủ đủ giấc")
                .recommendationLevel("OPTIONAL")
                .isFallback(false)
                .analyzedAt(OffsetDateTime.now(fixedClock))
                .build();

        when(userRepository.findByUsername("24520579")).thenReturn(Optional.of(studentUser));
        when(studentRepository.findById(2L)).thenReturn(Optional.of(studentEntity));
        when(mockAiService.analyzeAndSave(101L)).thenReturn(aiDto);

        Dass21ResultResponse submitted = aiEnabledService.submitAssessment(
                SubmitDass21Request.builder().answers(buildAnswers(3, 2, 4)).build(), "24520579");
        assertThat(submitted.getAiAnalysis()).isNotNull();
        assertThat(submitted.getAiAnalysis().getRecommendationLevel()).isEqualTo("OPTIONAL");
        verify(mockAiService).analyzeAndSave(101L);

        Dass21Result existing = Dass21Result.builder()
                .id(101L)
                .student(studentEntity)
                .testDate(OffsetDateTime.now(fixedClock))
                .depressionScore(16)
                .anxietyScore(12)
                .stressScore(18)
                .build();
        when(dass21ResultRepository.findByIdWithStudent(101L)).thenReturn(Optional.of(existing));

        Dass21ResultResponse reanalyzed = aiEnabledService.reanalyzeResult(101L, "24520579");
        assertThat(reanalyzed.getAiAnalysis()).isNotNull();
        assertThat(reanalyzed.getAiAnalysis().getId()).isEqualTo(77L);
        verify(mockAiService, org.mockito.Mockito.times(2)).analyzeAndSave(101L);

        Dass21Result otherResult = Dass21Result.builder().id(200L).student(otherStudentEntity).build();
        when(dass21ResultRepository.findByIdWithStudent(200L)).thenReturn(Optional.of(otherResult));
        assertThatThrownBy(() -> aiEnabledService.reanalyzeResult(200L, "24520579"))
                .isInstanceOf(AccessDeniedException.class);

        // Kiểm tra reanalyzeResult với ID null / không tồn tại
        assertThatThrownBy(() -> aiEnabledService.reanalyzeResult(null, "24520579"))
                .isInstanceOf(BadRequestException.class);
        when(dass21ResultRepository.findByIdWithStudent(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> aiEnabledService.reanalyzeResult(999L, "24520579"))
                .isInstanceOf(ResourceNotFoundException.class);

        // Kiểm tra lỗi trong AiAnalysisService không làm fail submitAssessment
        when(mockAiService.analyzeAndSave(101L)).thenThrow(new RuntimeException("AI temp down"));
        Dass21ResultResponse safeSubmit = aiEnabledService.submitAssessment(
                SubmitDass21Request.builder().answers(buildAnswers(3, 2, 4)).build(), "24520579");
        assertThat(safeSubmit).isNotNull();
        assertThat(safeSubmit.getId()).isEqualTo(101L);

        // Kiểm tra 5-arg @Autowired constructor với PlatformTransactionManager
        org.springframework.transaction.PlatformTransactionManager txManager =
                org.mockito.Mockito.mock(org.springframework.transaction.PlatformTransactionManager.class);
        lenient().when(txManager.getTransaction(any()))
                .thenReturn(new org.springframework.transaction.support.SimpleTransactionStatus());
        Dass21ServiceImpl txDassService = new Dass21ServiceImpl(
                dass21ResultRepository, studentRepository, userRepository, mockAiService, txManager);
        org.mockito.Mockito.doReturn(aiDto).when(mockAiService).analyzeAndSave(101L);

        Dass21ResultResponse txSubmit = txDassService.submitAssessment(
                SubmitDass21Request.builder().answers(buildAnswers(3, 2, 4)).build(), "24520579");
        assertThat(txSubmit.getAiAnalysis()).isNotNull();

        Dass21ResultResponse txReanalyze = txDassService.reanalyzeResult(101L, "24520579");
        assertThat(txReanalyze.getAiAnalysis()).isNotNull();
    }
}
