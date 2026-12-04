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
                "gemini-2.5-flash",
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

        // Kiểm tra payload gửi ra ngoài qua HttpClient không chứa bất kỳ PII nào và API key nằm ở header (không lộ trên URL)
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
                "gemini-2.5-flash",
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
                "gemini-2.5-flash",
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
