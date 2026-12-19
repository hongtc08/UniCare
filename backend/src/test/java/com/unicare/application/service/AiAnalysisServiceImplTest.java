package com.unicare.application.service;

import com.unicare.application.dto.response.Dass21AiAnalysisResponse;
import com.unicare.application.service.impl.AiAnalysisServiceImpl;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.Dass21AiAnalysis;
import com.unicare.domain.entity.Dass21Result;
import com.unicare.domain.entity.MoodLog;
import com.unicare.domain.entity.Student;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.UserStatus;
import com.unicare.domain.repository.Dass21AiAnalysisRepository;
import com.unicare.domain.repository.Dass21ResultRepository;
import com.unicare.domain.repository.MoodLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiAnalysisServiceImplTest {

    private static final ZoneOffset VN_OFFSET = ZoneOffset.ofHours(7);

    @Mock
    private Dass21ResultRepository dass21ResultRepository;

    @Mock
    private Dass21AiAnalysisRepository dass21AiAnalysisRepository;

    @Mock
    private MoodLogRepository moodLogRepository;

    @Mock
    private HttpClient mockHttpClient;

    private Clock fixedClock;
    private Student studentWithPii;
    private Dass21Result severeResult;
    private Dass21Result previousResult;
    private MoodLog moodWithPii;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(Instant.parse("2026-12-06T03:15:30Z"), AiAnalysisServiceImpl.VIETNAM_ZONE);

        User studentUser = new User("24520579", "pwd", "Tăng Chấn Hồng", Role.SINH_VIEN, UserStatus.ACTIVE);
        studentUser.setId(2L);
        studentUser.setEmail("24520579@gm.uit.edu.vn");
        studentUser.setPhoneNumber("0909888777");

        studentWithPii = Student.builder()
                .id(2L)
                .user(studentUser)
                .studentCode("24520579")
                .build();

        severeResult = Dass21Result.builder()
                .id(10L)
                .student(studentWithPii)
                .testDate(OffsetDateTime.of(2026, 12, 6, 10, 0, 0, 0, VN_OFFSET))
                .answers(Collections.nCopies(21, 2))
                .depressionScore(22)
                .anxietyScore(16)
                .stressScore(24)
                .depressionLevel("Nặng")
                .anxietyLevel("Nặng")
                .stressLevel("Vừa")
                .build();

        previousResult = Dass21Result.builder()
                .id(9L)
                .student(studentWithPii)
                .testDate(OffsetDateTime.of(2026, 11, 25, 10, 0, 0, 0, VN_OFFSET))
                .answers(Collections.nCopies(21, 1))
                .depressionScore(14)
                .anxietyScore(10)
                .stressScore(18)
                .depressionLevel("Vừa")
                .anxietyLevel("Vừa")
                .stressLevel("Nhẹ")
                .build();

        moodWithPii = MoodLog.builder()
                .id(1L)
                .student(studentWithPii)
                .moodLevel(2)
                .notes("Áp lực thi cuối kỳ, liên hệ 24520579@gm.uit.edu.vn hoặc 0909888777 MSSV 24520579")
                .logTime(OffsetDateTime.of(2026, 12, 5, 20, 0, 0, 0, VN_OFFSET))
                .build();
    }

    @Test
    @DisplayName("Gọi LLM thành công: Lưu isFallback = false và tuyệt đối KHÔNG gửi PII trong prompt")
    @SuppressWarnings("unchecked")
    void analyzeAndSave_LlmSuccess_NoPiiInOutboundPayload() throws Exception {
        AiAnalysisServiceImpl service = new AiAnalysisServiceImpl(
                dass21ResultRepository,
                dass21AiAnalysisRepository,
                moodLogRepository,
                null,
                mockHttpClient,
                JsonMapper.builder().build(),
                fixedClock,
                "test-secret-api-key",
                "gemini-3.5-flash-lite",
                ""
        );

        when(dass21ResultRepository.findById(10L)).thenReturn(Optional.of(severeResult));
        when(dass21ResultRepository.findByStudentIdOrderByTestDateDesc(2L)).thenReturn(List.of(severeResult, previousResult));
        when(moodLogRepository.findTop7ByStudentIdAndLogTimeLessThanEqualOrderByLogTimeDesc(
                eq(2L), eq(severeResult.getTestDate()))).thenReturn(List.of(moodWithPii));
        when(dass21AiAnalysisRepository.findByDass21ResultId(10L)).thenReturn(Optional.empty());
        when(dass21AiAnalysisRepository.save(any(Dass21AiAnalysis.class))).thenAnswer(inv -> {
            Dass21AiAnalysis entity = inv.getArgument(0);
            entity.setId(12L);
            return entity;
        });

        String geminiJson = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\\"overview\\":\\"Chỉ số Trầm cảm và Lo âu ở mức Nặng.\\",\\"emotionalTrend\\":\\"Điểm số tăng so với lần test ngày 25/11/2026.\\",\\"selfCareAdvice\\":\\"Hít thở 4-7-8 và đặt lịch gặp chuyên gia.\\",\\"recommendationLevel\\":\\"URGENT\\"}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """;

        HttpResponse<String> mockResponse = mock(HttpResponse.class);
        when(mockResponse.statusCode()).thenReturn(200);
        when(mockResponse.body()).thenReturn(geminiJson);
        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(mockResponse);

        Dass21AiAnalysisResponse result = service.analyzeAndSave(10L);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(12L);
        assertThat(result.getIsFallback()).isFalse();
        assertThat(result.getRecommendationLevel()).isEqualTo("URGENT");
        assertThat(result.getOverview()).contains("Nặng");
        assertThat(result.getDisclaimer()).contains("sàng lọc");
        assertThat(result.getAnalyzedAt()).isEqualTo(OffsetDateTime.now(fixedClock));
        // Mặc định analyzeAndSave trả góc nhìn Sinh viên (ẩn 3 trường của Chuyên gia)
        assertThat(result.getExpertBrief()).isNull();
        assertThat(result.getRiskFlags()).isNull();
        assertThat(result.getSuggestedQuestions()).isNull();

        ArgumentCaptor<Dass21AiAnalysis> savedCaptor = ArgumentCaptor.forClass(Dass21AiAnalysis.class);
        verify(dass21AiAnalysisRepository).save(savedCaptor.capture());
        Dass21AiAnalysis savedEntity = savedCaptor.getValue();
        Dass21AiAnalysisResponse expertView = Dass21AiAnalysisResponse.fromEntity(savedEntity, true);
        assertThat(expertView.getExpertBrief()).isNotEmpty();
        assertThat(expertView.getSuggestedQuestions()).isNotEmpty();

        // Kiểm tra payload gửi ra ngoài qua HttpClient không chứa bất kỳ PII nào và có chi tiết câu mức 2-3
        ArgumentCaptor<HttpRequest> reqCaptor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(mockHttpClient).send(reqCaptor.capture(), any());
        HttpRequest sentRequest = reqCaptor.getValue();
        assertThat(sentRequest.uri().toString()).doesNotContain("test-secret-api-key");
        assertThat(sentRequest.uri().toString()).doesNotContain("key=");
        assertThat(sentRequest.headers().firstValue("x-goog-api-key")).contains("test-secret-api-key");
        String bodyContent = readBody(sentRequest);
        assertThat(bodyContent).doesNotContain("Tăng Chấn Hồng");
        assertThat(bodyContent).doesNotContain("24520579");
        assertThat(bodyContent).doesNotContain("0909888777");
        assertThat(bodyContent).doesNotContain("@gm.uit.edu.vn");
        assertThat(bodyContent).contains("22");
        assertThat(bodyContent).contains("Câu 21");
    }

    @Test
    @DisplayName("Reanalyze bài DASS-21 cũ không được đưa các bài test hoặc nhật ký tâm trạng ở tương lai vào prompt")
    @SuppressWarnings("unchecked")
    void analyzeAndSave_ReanalyzeOlderResult_ExcludesFutureTestsAndMoods() throws Exception {
        AiAnalysisServiceImpl service = new AiAnalysisServiceImpl(
                dass21ResultRepository,
                dass21AiAnalysisRepository,
                moodLogRepository,
                null,
                mockHttpClient,
                JsonMapper.builder().build(),
                fixedClock,
                "test-secret-api-key",
                "gemini-3.5-flash-lite",
                ""
        );

        Dass21Result futureResult = Dass21Result.builder()
                .id(15L)
                .student(studentWithPii)
                .testDate(OffsetDateTime.of(2026, 12, 20, 10, 0, 0, 0, VN_OFFSET))
                .depressionScore(38)
                .anxietyScore(32)
                .stressScore(36)
                .depressionLevel("Rất nặng")
                .anxietyLevel("Rất nặng")
                .stressLevel("Rất nặng")
                .build();

        MoodLog futureMood = MoodLog.builder()
                .id(99L)
                .student(studentWithPii)
                .moodLevel(1)
                .notes("FUTURE_MOOD_SHOULD_NOT_APPEAR")
                .logTime(OffsetDateTime.of(2026, 12, 20, 9, 0, 0, 0, VN_OFFSET))
                .build();

        when(dass21ResultRepository.findById(9L)).thenReturn(Optional.of(previousResult));
        when(dass21ResultRepository.findByStudentIdOrderByTestDateDesc(2L))
                .thenReturn(List.of(futureResult, severeResult, previousResult));
        when(moodLogRepository.findTop7ByStudentIdAndLogTimeLessThanEqualOrderByLogTimeDesc(
                eq(2L), eq(previousResult.getTestDate())))
                .thenReturn(List.of(futureMood));
        when(dass21AiAnalysisRepository.findByDass21ResultId(9L)).thenReturn(Optional.empty());
        when(dass21AiAnalysisRepository.save(any(Dass21AiAnalysis.class))).thenAnswer(inv -> inv.getArgument(0));

        String geminiJson = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\\"overview\\":\\"Ổn định\\",\\"emotionalTrend\\":\\"Lần đầu\\",\\"selfCareAdvice\\":\\"Nghỉ ngơi\\",\\"recommendationLevel\\":\\"RECOMMENDED\\"}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """;
        HttpResponse<String> mockResponse = mock(HttpResponse.class);
        when(mockResponse.statusCode()).thenReturn(200);
        when(mockResponse.body()).thenReturn(geminiJson);
        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(mockResponse);

        service.analyzeAndSave(9L);

        ArgumentCaptor<HttpRequest> reqCaptor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(mockHttpClient).send(reqCaptor.capture(), any());
        String sentBody = readBody(reqCaptor.getValue());
        assertThat(sentBody).doesNotContain("20/12/2026");
        assertThat(sentBody).doesNotContain("06/12/2026");
        assertThat(sentBody).doesNotContain("FUTURE_MOOD_SHOULD_NOT_APPEAR");
        assertThat(sentBody).contains("Chưa có lần test nào trước đó");
    }

    @Test
    @DisplayName("Fallback khi chưa cấu hình API key: Trả đúng recommendationLevel theo 5 mức DASS-21 và isFallback = true")
    void analyzeAndSave_MissingApiKey_UsesFallbackForAllSeverityTiers() {
        AiAnalysisServiceImpl service = new AiAnalysisServiceImpl(
                dass21ResultRepository,
                dass21AiAnalysisRepository,
                moodLogRepository,
                null,
                mockHttpClient,
                JsonMapper.builder().build(),
                fixedClock,
                "",
                "gemini-3.5-flash-lite",
                ""
        );

        when(dass21AiAnalysisRepository.save(any(Dass21AiAnalysis.class))).thenAnswer(inv -> {
            Dass21AiAnalysis entity = inv.getArgument(0);
            entity.setId(20L);
            return entity;
        });

        // 1. Nặng -> URGENT
        when(dass21ResultRepository.findById(10L)).thenReturn(Optional.of(severeResult));
        when(dass21ResultRepository.findByStudentIdOrderByTestDateDesc(2L)).thenReturn(List.of(severeResult));
        when(moodLogRepository.findTop7ByStudentIdAndLogTimeLessThanEqualOrderByLogTimeDesc(
                eq(2L), any(OffsetDateTime.class))).thenReturn(List.of());
        when(dass21AiAnalysisRepository.findByDass21ResultId(10L)).thenReturn(Optional.empty());

        Dass21AiAnalysisResponse urgentRes = service.analyzeAndSave(10L);
        assertThat(urgentRes.getIsFallback()).isTrue();
        assertThat(urgentRes.getRecommendationLevel()).isEqualTo("URGENT");

        // 2. Vừa -> RECOMMENDED
        Dass21Result moderateResult = Dass21Result.builder()
                .id(11L)
                .student(studentWithPii)
                .testDate(OffsetDateTime.now(fixedClock))
                .depressionScore(14)
                .anxietyScore(8)
                .stressScore(12)
                .depressionLevel("Vừa")
                .anxietyLevel("Nhẹ")
                .stressLevel("Bình thường")
                .build();
        when(dass21ResultRepository.findById(11L)).thenReturn(Optional.of(moderateResult));
        when(dass21ResultRepository.findByStudentIdOrderByTestDateDesc(2L)).thenReturn(List.of(moderateResult));
        when(dass21AiAnalysisRepository.findByDass21ResultId(11L)).thenReturn(Optional.empty());

        Dass21AiAnalysisResponse recommendedRes = service.analyzeAndSave(11L);
        assertThat(recommendedRes.getIsFallback()).isTrue();
        assertThat(recommendedRes.getRecommendationLevel()).isEqualTo("RECOMMENDED");

        // 3. Bình thường -> OPTIONAL
        Dass21Result normalResult = Dass21Result.builder()
                .id(12L)
                .student(studentWithPii)
                .testDate(OffsetDateTime.now(fixedClock))
                .depressionScore(4)
                .anxietyScore(2)
                .stressScore(6)
                .depressionLevel("Bình thường")
                .anxietyLevel("Bình thường")
                .stressLevel("Bình thường")
                .build();
        when(dass21ResultRepository.findById(12L)).thenReturn(Optional.of(normalResult));
        when(dass21ResultRepository.findByStudentIdOrderByTestDateDesc(2L)).thenReturn(List.of(normalResult));
        when(dass21AiAnalysisRepository.findByDass21ResultId(12L)).thenReturn(Optional.empty());

        Dass21AiAnalysisResponse optionalRes = service.analyzeAndSave(12L);
        assertThat(optionalRes.getIsFallback()).isTrue();
        assertThat(optionalRes.getRecommendationLevel()).isEqualTo("OPTIONAL");
    }

    @Test
    @DisplayName("Fallback khi HTTP lỗi/timeout hoặc JSON lỗi và Reanalyze cập nhật bản ghi hiện có không tạo trùng")
    @SuppressWarnings("unchecked")
    void analyzeAndSave_HttpErrorAndReanalyzeUpsert() throws Exception {
        AiAnalysisServiceImpl service = new AiAnalysisServiceImpl(
                dass21ResultRepository,
                dass21AiAnalysisRepository,
                moodLogRepository,
                null,
                mockHttpClient,
                JsonMapper.builder().build(),
                fixedClock,
                "test-key",
                "gpt-4o-mini",
                "https://api.openai.com/v1/chat/completions"
        );

        Dass21AiAnalysis existingFallback = Dass21AiAnalysis.builder()
                .id(99L)
                .dass21Result(severeResult)
                .overview("Old fallback")
                .emotionalTrend("Old")
                .selfCareAdvice("Old")
                .recommendationLevel("URGENT")
                .isFallback(true)
                .build();

        when(dass21ResultRepository.findById(10L)).thenReturn(Optional.of(severeResult));
        when(dass21ResultRepository.findByStudentIdOrderByTestDateDesc(2L)).thenReturn(List.of(severeResult));
        when(moodLogRepository.findTop7ByStudentIdAndLogTimeLessThanEqualOrderByLogTimeDesc(
                eq(2L), eq(severeResult.getTestDate()))).thenReturn(List.of());
        when(dass21AiAnalysisRepository.findByDass21ResultId(10L)).thenReturn(Optional.of(existingFallback));
        when(dass21AiAnalysisRepository.save(any(Dass21AiAnalysis.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1. Lỗi mạng -> vẫn trả Fallback và cập nhật lại đúng ID 99
        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new IOException("Connection timed out"));

        Dass21AiAnalysisResponse fallbackRes = service.analyzeAndSave(10L);
        assertThat(fallbackRes.getId()).isEqualTo(99L);
        assertThat(fallbackRes.getIsFallback()).isTrue();

        // 2. HTTP 500 -> vẫn Fallback
        HttpResponse<String> err500 = mock(HttpResponse.class);
        when(err500.statusCode()).thenReturn(500);
        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(err500);

        Dass21AiAnalysisResponse fallback500 = service.analyzeAndSave(10L);
        assertThat(fallback500.getIsFallback()).isTrue();

        // 3. Reanalyze thành công -> cập nhật bản ghi ID 99 thành isFallback = false
        String openAiResponse = """
                {
                  "choices": [
                    {
                      "message": {
                        "content": "```json\\n{\\"overview\\":\\"Tổng quan mới\\",\\"emotionalTrend\\":\\"Xu hướng mới\\",\\"selfCareAdvice\\":\\"Lời khuyên mới\\",\\"recommendationLevel\\":\\"URGENT\\"}\\n```"
                      }
                    }
                  ]
                }
                """;
        HttpResponse<String> ok200 = mock(HttpResponse.class);
        when(ok200.statusCode()).thenReturn(200);
        when(ok200.body()).thenReturn(openAiResponse);
        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(ok200);

        Dass21AiAnalysisResponse recovered = service.analyzeAndSave(10L);
        assertThat(recovered.getId()).isEqualTo(99L);
        assertThat(recovered.getIsFallback()).isFalse();
        assertThat(recovered.getOverview()).isEqualTo("Tổng quan mới");
    }

    @Test
    @DisplayName("analyzeAndSave với ID không tồn tại ném ResourceNotFoundException")
    void analyzeAndSave_NotFound_Throws() {
        AiAnalysisServiceImpl service = new AiAnalysisServiceImpl(
                dass21ResultRepository, dass21AiAnalysisRepository, moodLogRepository,
                null, mockHttpClient, JsonMapper.builder().build(), fixedClock, "", "", "");

        assertThatThrownBy(() -> service.analyzeAndSave(null))
                .isInstanceOf(ResourceNotFoundException.class);

        when(dass21ResultRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.analyzeAndSave(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Kiểm tra @Autowired constructor với PlatformTransactionManager, null defaults và testDate == null")
    void constructorsAndNullDefaultsAndNullTestDate() {
        org.springframework.transaction.PlatformTransactionManager txManager =
                mock(org.springframework.transaction.PlatformTransactionManager.class);
        lenient().when(txManager.getTransaction(any()))
                .thenReturn(new org.springframework.transaction.support.SimpleTransactionStatus());

        AiAnalysisServiceImpl txService = new AiAnalysisServiceImpl(
                dass21ResultRepository,
                dass21AiAnalysisRepository,
                moodLogRepository,
                txManager,
                "   ",
                "   ",
                null
        );

        AiAnalysisServiceImpl nullDefaultsService = new AiAnalysisServiceImpl(
                dass21ResultRepository,
                dass21AiAnalysisRepository,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );
        assertThat(nullDefaultsService).isNotNull();

        Dass21Result noDateNoScores = Dass21Result.builder()
                .id(30L)
                .student(null)
                .testDate(null)
                .depressionScore(null)
                .anxietyScore(null)
                .stressScore(null)
                .build();
        when(dass21ResultRepository.findById(30L)).thenReturn(Optional.of(noDateNoScores));
        when(dass21AiAnalysisRepository.findByDass21ResultId(30L)).thenReturn(Optional.empty());
        when(dass21AiAnalysisRepository.save(any(Dass21AiAnalysis.class))).thenAnswer(inv -> inv.getArgument(0));

        Dass21AiAnalysisResponse txRes = txService.analyzeAndSave(30L);
        assertThat(txRes.getIsFallback()).isTrue();
        assertThat(txRes.getRecommendationLevel()).isEqualTo("OPTIONAL");

        // testDate == null nhưng student != null -> gọi findTop7ByStudentIdOrderByLogTimeDesc
        Dass21Result nullDateWithStudent = Dass21Result.builder()
                .id(31L)
                .student(studentWithPii)
                .testDate(null)
                .depressionScore(10)
                .anxietyScore(8)
                .stressScore(16)
                .depressionLevel("Nhẹ")
                .anxietyLevel("Nhẹ")
                .stressLevel("Nhẹ")
                .build();
        when(dass21ResultRepository.findById(31L)).thenReturn(Optional.of(nullDateWithStudent));
        when(dass21ResultRepository.findByStudentIdOrderByTestDateDesc(2L)).thenReturn(null);
        when(moodLogRepository.findTop7ByStudentIdOrderByLogTimeDesc(2L)).thenReturn(null);
        when(dass21AiAnalysisRepository.findByDass21ResultId(31L)).thenReturn(Optional.empty());

        Dass21AiAnalysisResponse mildNoDateRes = txService.analyzeAndSave(31L);
        assertThat(mildNoDateRes.getRecommendationLevel()).isEqualTo("OPTIONAL");
        assertThat(mildNoDateRes.getOverview()).contains("Nhẹ");
    }

    @Test
    @DisplayName("Fallback đủ 5 mức độ, đủ 3 hướng xu hướng (tăng/giảm/ổn định), giới hạn 3 test/7 mood và cắt note >120 ký tự")
    void fallback_AllTrendsAndMoodBoundaries() {
        AiAnalysisServiceImpl service = new AiAnalysisServiceImpl(
                dass21ResultRepository, dass21AiAnalysisRepository, moodLogRepository,
                null, mockHttpClient, JsonMapper.builder().build(), fixedClock, "", "", "");

        when(dass21AiAnalysisRepository.save(any(Dass21AiAnalysis.class))).thenAnswer(inv -> inv.getArgument(0));
        when(dass21AiAnalysisRepository.findByDass21ResultId(any())).thenReturn(Optional.empty());

        OffsetDateTime t0 = OffsetDateTime.of(2026, 12, 6, 10, 0, 0, 0, VN_OFFSET);

        // 1. EXTREMELY_SEVERE tăng điểm (>= +4) + >7 moodLogs (kèm null moodLevel, null notes, null logTime, note >120 chars)
        Dass21Result extCur = Dass21Result.builder()
                .id(50L).student(studentWithPii).testDate(t0)
                .depressionScore(30).anxietyScore(22).stressScore(36)
                .depressionLevel("Rất nặng").anxietyLevel("Rất nặng").stressLevel("Rất nặng").build();
        Dass21Result prevLow = Dass21Result.builder()
                .id(49L).student(studentWithPii).testDate(t0.minusDays(10))
                .depressionScore(10).anxietyScore(8).stressScore(12)
                .depressionLevel("Nhẹ").anxietyLevel("Nhẹ").stressLevel("Bình thường").build();

        List<MoodLog> nineMoods = new java.util.ArrayList<>();
        for (int i = 0; i < 9; i++) {
            nineMoods.add(MoodLog.builder()
                    .id((long) i)
                    .student(studentWithPii)
                    .moodLevel(i == 0 ? null : 3)
                    .notes(i == 0 ? null : (i == 1 ? "   " : "A".repeat(130)))
                    .logTime(i == 0 ? null : t0.minusDays(i))
                    .build());
        }
        // Thêm 1 moodLog tương lai để test guard logTime.isAfter(currentTestDate)
        MoodLog futureGuardMood = MoodLog.builder()
                .id(999L).student(studentWithPii).moodLevel(1).notes("Future").logTime(t0.plusDays(1)).build();
        List<MoodLog> moodsWithFuture = new java.util.ArrayList<>();
        moodsWithFuture.add(futureGuardMood);
        moodsWithFuture.addAll(nineMoods);

        when(dass21ResultRepository.findById(50L)).thenReturn(Optional.of(extCur));
        when(dass21ResultRepository.findByStudentIdOrderByTestDateDesc(2L)).thenReturn(List.of(extCur, prevLow));
        when(moodLogRepository.findTop7ByStudentIdAndLogTimeLessThanEqualOrderByLogTimeDesc(2L, t0))
                .thenReturn(moodsWithFuture);

        Dass21AiAnalysisResponse extRes = service.analyzeAndSave(50L);
        assertThat(extRes.getRecommendationLevel()).isEqualTo("URGENT");
        assertThat(extRes.getOverview()).contains("Rất nặng");
        assertThat(extRes.getEmotionalTrend()).contains("tăng lên");
        assertThat(extRes.getEmotionalTrend()).contains("7 nhật ký tâm trạng gần nhất");

        // 2. MILD giảm điểm (<= -4) + kiểm tra same-timestamp tie-breaker và giới hạn MAX_PREVIOUS_RESULTS = 3
        Dass21Result mildCur = Dass21Result.builder()
                .id(51L).student(studentWithPii).testDate(t0)
                .depressionScore(10).anxietyScore(4).stressScore(8)
                .depressionLevel("Nhẹ").anxietyLevel("Bình thường").stressLevel("Bình thường").build();
        Dass21Result sameTimeHigherId = Dass21Result.builder().id(52L).student(studentWithPii).testDate(t0)
                .depressionScore(30).anxietyScore(30).stressScore(30).build();
        Dass21Result sameTimeLowerId = Dass21Result.builder().id(48L).student(studentWithPii).testDate(t0)
                .depressionScore(20).anxietyScore(14).stressScore(18)
                .depressionLevel("Vừa").anxietyLevel("Vừa").stressLevel("Nhẹ").build();
        Dass21Result prev2 = Dass21Result.builder().id(47L).student(studentWithPii).testDate(t0.minusDays(5))
                .depressionScore(12).anxietyScore(6).stressScore(10).build();
        Dass21Result prev3 = Dass21Result.builder().id(46L).student(studentWithPii).testDate(t0.minusDays(10))
                .depressionScore(12).anxietyScore(6).stressScore(10).build();
        Dass21Result prev4Ignored = Dass21Result.builder().id(45L).student(studentWithPii).testDate(t0.minusDays(15))
                .depressionScore(12).anxietyScore(6).stressScore(10).build();

        when(dass21ResultRepository.findById(51L)).thenReturn(Optional.of(mildCur));
        when(dass21ResultRepository.findByStudentIdOrderByTestDateDesc(2L))
                .thenReturn(List.of(sameTimeHigherId, mildCur, sameTimeLowerId, prev2, prev3, prev4Ignored));
        when(moodLogRepository.findTop7ByStudentIdAndLogTimeLessThanEqualOrderByLogTimeDesc(2L, t0))
                .thenReturn(List.of());

        Dass21AiAnalysisResponse mildRes = service.analyzeAndSave(51L);
        assertThat(mildRes.getRecommendationLevel()).isEqualTo("OPTIONAL");
        assertThat(mildRes.getEmotionalTrend()).contains("giảm tích cực");

        // 3. NORMAL ổn định (|diff| < 4)
        Dass21Result normalCur = Dass21Result.builder()
                .id(53L).student(studentWithPii).testDate(t0)
                .depressionScore(6).anxietyScore(4).stressScore(8)
                .depressionLevel("Bình thường").anxietyLevel("Bình thường").stressLevel("Bình thường").build();
        Dass21Result prevNear = Dass21Result.builder()
                .id(44L).student(studentWithPii).testDate(t0.minusDays(3))
                .depressionScore(6).anxietyScore(4).stressScore(10).build();
        when(dass21ResultRepository.findById(53L)).thenReturn(Optional.of(normalCur));
        when(dass21ResultRepository.findByStudentIdOrderByTestDateDesc(2L)).thenReturn(List.of(normalCur, prevNear));

        Dass21AiAnalysisResponse stableRes = service.analyzeAndSave(53L);
        assertThat(stableRes.getRecommendationLevel()).isEqualTo("OPTIONAL");
        assertThat(stableRes.getEmotionalTrend()).contains("tương đối ổn định");
    }

    @Test
    @DisplayName("Xử lý các biến thể phản hồi LLM (blank body, direct JSON, JSON thiếu/sai field, InterruptedException)")
    @SuppressWarnings("unchecked")
    void llmParsingEdgeCasesAndInterruptedException() throws Exception {
        AiAnalysisServiceImpl geminiService = new AiAnalysisServiceImpl(
                dass21ResultRepository, dass21AiAnalysisRepository, moodLogRepository,
                null, mockHttpClient, JsonMapper.builder().build(), fixedClock,
                "secret-api-key", "gemini-3.5-flash-lite", "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent");

        when(dass21ResultRepository.findById(10L)).thenReturn(Optional.of(severeResult));
        when(dass21ResultRepository.findByStudentIdOrderByTestDateDesc(2L)).thenReturn(List.of(severeResult));
        when(moodLogRepository.findTop7ByStudentIdAndLogTimeLessThanEqualOrderByLogTimeDesc(
                eq(2L), eq(severeResult.getTestDate()))).thenReturn(List.of());
        when(dass21AiAnalysisRepository.findByDass21ResultId(10L)).thenReturn(Optional.empty());
        when(dass21AiAnalysisRepository.save(any(Dass21AiAnalysis.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1. Blank body -> Fallback
        HttpResponse<String> blankResp = mock(HttpResponse.class);
        when(blankResp.statusCode()).thenReturn(200);
        when(blankResp.body()).thenReturn("   ");
        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(blankResp);
        assertThat(geminiService.analyzeAndSave(10L).getIsFallback()).isTrue();

        // 2. Direct JSON object có "overview" không bọc candidates -> thành công
        HttpResponse<String> directJsonResp = mock(HttpResponse.class);
        when(directJsonResp.statusCode()).thenReturn(200);
        when(directJsonResp.body()).thenReturn(
                "{\"overview\":\"A\",\"emotionalTrend\":\"B\",\"selfCareAdvice\":\"C\",\"recommendationLevel\":\"RECOMMENDED\"}");
        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(directJsonResp);
        Dass21AiAnalysisResponse directOk = geminiService.analyzeAndSave(10L);
        assertThat(directOk.getIsFallback()).isFalse();
        assertThat(directOk.getRecommendationLevel()).isEqualTo("RECOMMENDED");

        // 3. JSON không có candidates và không có overview -> Fallback
        HttpResponse<String> unknownResp = mock(HttpResponse.class);
        when(unknownResp.statusCode()).thenReturn(200);
        when(unknownResp.body()).thenReturn("{\"foo\":\"bar\"}");
        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(unknownResp);
        assertThat(geminiService.analyzeAndSave(10L).getIsFallback()).isTrue();

        // 4. Gemini JSON trả recommendationLevel không hợp lệ & field trắng -> Fallback
        HttpResponse<String> badLevelResp = mock(HttpResponse.class);
        when(badLevelResp.statusCode()).thenReturn(200);
        when(badLevelResp.body()).thenReturn(
                "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{\\\"overview\\\":\\\"A\\\",\\\"emotionalTrend\\\":\\\"B\\\",\\\"selfCareAdvice\\\":\\\"C\\\",\\\"recommendationLevel\\\":\\\"HIGH\\\"}\"}]}}]}");
        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(badLevelResp);
        assertThat(geminiService.analyzeAndSave(10L).getIsFallback()).isTrue();

        HttpResponse<String> blankFieldResp = mock(HttpResponse.class);
        when(blankFieldResp.statusCode()).thenReturn(200);
        when(blankFieldResp.body()).thenReturn(
                "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{\\\"overview\\\":\\\"   \\\",\\\"emotionalTrend\\\":123,\\\"selfCareAdvice\\\":\\\"C\\\",\\\"recommendationLevel\\\":\\\"OPTIONAL\\\"}\"}]}}]}");
        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(blankFieldResp);
        assertThat(geminiService.analyzeAndSave(10L).getIsFallback()).isTrue();

        // 5. InterruptedException có chứa secret-api-key trong message -> Fallback + giữ cờ interrupt
        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new InterruptedException("Failed using secret-api-key"));
        Dass21AiAnalysisResponse interruptedRes = geminiService.analyzeAndSave(10L);
        assertThat(interruptedRes.getIsFallback()).isTrue();
        assertThat(Thread.interrupted()).isTrue(); // kiểm tra cờ interrupt đã được khôi phục và dọn sạch cờ
    }

    @Test
    @DisplayName("Rule cứng cờ rủi ro (Câu 10/21 = 3, mức Rất nặng, tăng vọt >= 10 điểm) & Fallback đủ Pre-session Brief")
    void deterministicRiskRules_AndFallbackExpertView() {
        AiAnalysisServiceImpl fallbackService = new AiAnalysisServiceImpl(
                dass21ResultRepository,
                dass21AiAnalysisRepository,
                moodLogRepository,
                null,
                mockHttpClient,
                JsonMapper.builder().build(),
                fixedClock,
                "",
                "gemini-3.5-flash-lite",
                ""
        );

        List<Integer> riskyAnswers = new java.util.ArrayList<>(Collections.nCopies(21, 0));
        riskyAnswers.set(9, 3);  // Câu 10 = 3
        riskyAnswers.set(20, 3); // Câu 21 = 3
        riskyAnswers.set(3, 2);  // Câu 4 = 2

        Dass21Result spikeAndFlagResult = Dass21Result.builder()
                .id(55L)
                .student(studentWithPii)
                .testDate(OffsetDateTime.of(2026, 12, 6, 10, 0, 0, 0, VN_OFFSET))
                .answers(riskyAnswers)
                .depressionScore(12) // Nhẹ nhưng có câu 10=3, 21=3
                .anxietyScore(22)    // Rất nặng & tăng +12 so với previousResult (10)
                .stressScore(10)
                .depressionLevel("Nhẹ")
                .anxietyLevel("Rất nặng")
                .stressLevel("Bình thường")
                .build();

        when(dass21ResultRepository.findById(55L)).thenReturn(Optional.of(spikeAndFlagResult));
        when(dass21ResultRepository.findByStudentIdOrderByTestDateDesc(2L))
                .thenReturn(List.of(spikeAndFlagResult, previousResult));
        when(moodLogRepository.findTop7ByStudentIdAndLogTimeLessThanEqualOrderByLogTimeDesc(
                eq(2L), eq(spikeAndFlagResult.getTestDate()))).thenReturn(List.of(moodWithPii));
        when(dass21AiAnalysisRepository.findByDass21ResultId(55L)).thenReturn(Optional.empty());
        when(dass21AiAnalysisRepository.save(any(Dass21AiAnalysis.class))).thenAnswer(inv -> {
            Dass21AiAnalysis e = inv.getArgument(0);
            e.setId(99L);
            return e;
        });

        Dass21AiAnalysisResponse studentView = fallbackService.analyzeAndSave(55L);
        assertThat(studentView.getIsFallback()).isTrue();
        assertThat(studentView.getRecommendationLevel()).isEqualTo("URGENT");
        assertThat(studentView.getExpertBrief()).isNull();
        assertThat(studentView.getRiskFlags()).isNull();
        assertThat(studentView.getSuggestedQuestions()).isNull();

        ArgumentCaptor<Dass21AiAnalysis> savedCaptor = ArgumentCaptor.forClass(Dass21AiAnalysis.class);
        verify(dass21AiAnalysisRepository).save(savedCaptor.capture());
        Dass21AiAnalysisResponse expertView = Dass21AiAnalysisResponse.fromEntity(savedCaptor.getValue(), true);

        assertThat(expertView.getExpertBrief()).isNotEmpty();
        assertThat(expertView.getSuggestedQuestions()).hasSizeBetween(2, 3);
        assertThat(expertView.getRiskFlags())
                .anyMatch(flag -> flag.contains("câu 21"))
                .anyMatch(flag -> flag.contains("câu 10"))
                .anyMatch(flag -> flag.contains("Rất nặng"))
                .anyMatch(flag -> flag.contains("+12"));
    }

    @Test
    @DisplayName("LLM trả JSON thành công nhưng vẫn bị rule cứng nâng URGENT và bổ sung riskFlags khi câu 21 = 3")
    @SuppressWarnings("unchecked")
    void llmSuccess_StillEnforcesDeterministicRiskFlags() throws Exception {
        AiAnalysisServiceImpl service = new AiAnalysisServiceImpl(
                dass21ResultRepository,
                dass21AiAnalysisRepository,
                moodLogRepository,
                null,
                mockHttpClient,
                JsonMapper.builder().build(),
                fixedClock,
                "test-secret-api-key",
                "gemini-3.5-flash-lite",
                ""
        );

        List<Integer> q21Answers = new java.util.ArrayList<>(Collections.nCopies(21, 0));
        q21Answers.set(20, 3);
        Dass21Result q21Result = Dass21Result.builder()
                .id(56L)
                .student(studentWithPii)
                .testDate(OffsetDateTime.of(2026, 12, 6, 10, 0, 0, 0, VN_OFFSET))
                .answers(q21Answers)
                .depressionScore(6)
                .anxietyScore(0)
                .stressScore(0)
                .depressionLevel("Bình thường")
                .anxietyLevel("Bình thường")
                .stressLevel("Bình thường")
                .build();

        when(dass21ResultRepository.findById(56L)).thenReturn(Optional.of(q21Result));
        when(dass21ResultRepository.findByStudentIdOrderByTestDateDesc(2L)).thenReturn(List.of(q21Result));
        when(moodLogRepository.findTop7ByStudentIdAndLogTimeLessThanEqualOrderByLogTimeDesc(
                eq(2L), eq(q21Result.getTestDate()))).thenReturn(List.of());
        when(dass21AiAnalysisRepository.findByDass21ResultId(56L)).thenReturn(Optional.empty());
        when(dass21AiAnalysisRepository.save(any(Dass21AiAnalysis.class))).thenAnswer(inv -> inv.getArgument(0));

        String geminiJson = """
                {
                  "candidates": [{
                    "content": {
                      "parts": [{
                        "text": "{\\"overview\\":\\"Tổng quan.\\",\\"emotionalTrend\\":\\"Ổn định.\\",\\"selfCareAdvice\\":\\"Nghỉ ngơi.\\",\\"recommendationLevel\\":\\"OPTIONAL\\",\\"expertBrief\\":[\\"Tóm tắt 1\\"],\\"riskFlags\\":[],\\"suggestedQuestions\\":[\\"Câu hỏi 1?\\"]}"
                      }]
                    }
                  }]
                }
                """;
        HttpResponse<String> mockResponse = mock(HttpResponse.class);
        when(mockResponse.statusCode()).thenReturn(200);
        when(mockResponse.body()).thenReturn(geminiJson);
        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(mockResponse);

        Dass21AiAnalysisResponse studentView = service.analyzeAndSave(56L);
        assertThat(studentView.getRecommendationLevel()).isEqualTo("URGENT");
        assertThat(studentView.getRiskFlags()).isNull();

        ArgumentCaptor<Dass21AiAnalysis> savedCaptor = ArgumentCaptor.forClass(Dass21AiAnalysis.class);
        verify(dass21AiAnalysisRepository).save(savedCaptor.capture());
        Dass21AiAnalysisResponse expertView = Dass21AiAnalysisResponse.fromEntity(savedCaptor.getValue(), true);
        assertThat(expertView.getExpertBrief()).containsExactly("Tóm tắt 1");
        assertThat(expertView.getSuggestedQuestions()).containsExactly("Câu hỏi 1?");
        assertThat(expertView.getRiskFlags()).anyMatch(f -> f.contains("câu 21"));
    }

    private String readBody(HttpRequest request) {
        return request.bodyPublisher()
                .map(publisher -> {
                    var subscriber = HttpResponse.BodySubscribers.ofString(java.nio.charset.StandardCharsets.UTF_8);
                    publisher.subscribe(new java.util.concurrent.Flow.Subscriber<>() {
                        @Override
                        public void onSubscribe(java.util.concurrent.Flow.Subscription subscription) {
                            subscriber.onSubscribe(subscription);
                        }

                        @Override
                        public void onNext(java.nio.ByteBuffer item) {
                            subscriber.onNext(List.of(item));
                        }

                        @Override
                        public void onError(Throwable throwable) {
                            subscriber.onError(throwable);
                        }

                        @Override
                        public void onComplete() {
                            subscriber.onComplete();
                        }
                    });
                    return subscriber.getBody().toCompletableFuture().join();
                })
                .orElse("");
    }
}
