package com.unicare.application.service.impl;

import com.unicare.application.dto.response.Dass21AiAnalysisResponse;
import com.unicare.application.service.AiAnalysisService;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.Dass21AiAnalysis;
import com.unicare.domain.entity.Dass21Result;
import com.unicare.domain.entity.MoodLog;
import com.unicare.domain.enums.Dass21Severity;
import com.unicare.domain.enums.Dass21Subscale;
import com.unicare.domain.repository.Dass21AiAnalysisRepository;
import com.unicare.domain.repository.Dass21ResultRepository;
import com.unicare.domain.repository.MoodLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Triển khai phân tích kết quả DASS-21 qua LLM (ẩn danh tuyệt đối PII) kèm cơ chế Fallback chuẩn hóa.
 * Lời gọi HTTP được thực hiện hoàn toàn bên ngoài transaction database.
 */
@Service
public class AiAnalysisServiceImpl implements AiAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(AiAnalysisServiceImpl.class);
    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    public static final String LEVEL_OPTIONAL = "OPTIONAL";
    public static final String LEVEL_RECOMMENDED = "RECOMMENDED";
    public static final String LEVEL_URGENT = "URGENT";

    private static final Set<String> VALID_RECOMMENDATION_LEVELS =
            Set.of(LEVEL_OPTIONAL, LEVEL_RECOMMENDED, LEVEL_URGENT);

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(8);
    private static final int MAX_PREVIOUS_RESULTS = 3;
    private static final int MAX_MOOD_LOGS = 7;
    private static final int MAX_NOTE_LENGTH = 120;
    private static final String DEFAULT_GEMINI_MODEL = "gemini-2.5-flash";
    private static final String GEMINI_URL_TEMPLATE =
            "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent";

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern PHONE_PATTERN =
            Pattern.compile("(?<!\\d)(?:\\+?84|0)(?:\\d[\\s.-]?){8,10}\\d(?!\\d)");
    private static final Pattern STUDENT_CODE_PATTERN =
            Pattern.compile("\\b\\d{8,10}\\b");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final Dass21ResultRepository dass21ResultRepository;
    private final Dass21AiAnalysisRepository dass21AiAnalysisRepository;
    private final MoodLogRepository moodLogRepository;
    private final TransactionTemplate readTransactionTemplate;
    private final TransactionTemplate writeTransactionTemplate;
    private final HttpClient httpClient;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final String apiKey;
    private final String model;
    private final String apiUrl;

    @Autowired
    public AiAnalysisServiceImpl(
            Dass21ResultRepository dass21ResultRepository,
            Dass21AiAnalysisRepository dass21AiAnalysisRepository,
            MoodLogRepository moodLogRepository,
            PlatformTransactionManager transactionManager,
            @Value("${app.ai.api-key:${UNICARE_AI_API_KEY:}}") String apiKey,
            @Value("${app.ai.model:${UNICARE_AI_MODEL:" + DEFAULT_GEMINI_MODEL + "}}") String model,
            @Value("${app.ai.api-url:${UNICARE_AI_API_URL:}}") String apiUrl
    ) {
        this(
                dass21ResultRepository,
                dass21AiAnalysisRepository,
                moodLogRepository,
                createTransactionTemplate(transactionManager, true),
                createTransactionTemplate(transactionManager, false),
                HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build(),
                JsonMapper.builder().build(),
                Clock.system(VIETNAM_ZONE),
                apiKey,
                model,
                apiUrl
        );
    }

    public AiAnalysisServiceImpl(
            Dass21ResultRepository dass21ResultRepository,
            Dass21AiAnalysisRepository dass21AiAnalysisRepository,
            MoodLogRepository moodLogRepository,
            TransactionTemplate transactionTemplate,
            HttpClient httpClient,
            JsonMapper jsonMapper,
            Clock clock,
            String apiKey,
            String model,
            String apiUrl
    ) {
        this(
                dass21ResultRepository,
                dass21AiAnalysisRepository,
                moodLogRepository,
                transactionTemplate,
                transactionTemplate,
                httpClient,
                jsonMapper,
                clock,
                apiKey,
                model,
                apiUrl
        );
    }

    private AiAnalysisServiceImpl(
            Dass21ResultRepository dass21ResultRepository,
            Dass21AiAnalysisRepository dass21AiAnalysisRepository,
            MoodLogRepository moodLogRepository,
            TransactionTemplate readTransactionTemplate,
            TransactionTemplate writeTransactionTemplate,
            HttpClient httpClient,
            JsonMapper jsonMapper,
            Clock clock,
            String apiKey,
            String model,
            String apiUrl
    ) {
        this.dass21ResultRepository = dass21ResultRepository;
        this.dass21AiAnalysisRepository = dass21AiAnalysisRepository;
        this.moodLogRepository = moodLogRepository;
        this.readTransactionTemplate = readTransactionTemplate;
        this.writeTransactionTemplate = writeTransactionTemplate;
        this.httpClient = httpClient != null
                ? httpClient
                : HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
        this.jsonMapper = jsonMapper != null ? jsonMapper : JsonMapper.builder().build();
        this.clock = clock != null ? clock : Clock.system(VIETNAM_ZONE);
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.model = (model != null && !model.isBlank()) ? model.trim() : DEFAULT_GEMINI_MODEL;
        this.apiUrl = apiUrl != null ? apiUrl.trim() : "";
    }

    @Override
    public Dass21AiAnalysisResponse analyzeAndSave(Long dass21ResultId) {
        if (dass21ResultId == null) {
            throw new ResourceNotFoundException("Không tìm thấy kết quả DASS-21 để phân tích");
        }

        // Bước 1: Đọc dữ liệu ẩn danh (không mang PII) trong transaction ngắn
        AnonymizedContext context = executeRead(() -> loadAnonymizedContext(dass21ResultId));

        // Bước 2: Gọi LLM bên ngoài hoàn toàn @Transactional; lỗi/timeout chuyển ngay sang Fallback
        AnalysisPayload payload = callLlmOrFallback(context);

        // Bước 3: Lưu/cập nhật 1-1 vào dass21_ai_analyses trong transaction ngắn riêng biệt
        Dass21AiAnalysis saved = executeWrite(() -> upsertAnalysis(dass21ResultId, payload));
        return Dass21AiAnalysisResponse.fromEntity(saved);
    }

    private AnonymizedContext loadAnonymizedContext(Long dass21ResultId) {
        Dass21Result current = dass21ResultRepository.findById(dass21ResultId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy kết quả DASS-21 với mã ID: " + dass21ResultId));

        Long studentId = current.getStudent() != null ? current.getStudent().getId() : null;
        OffsetDateTime currentTestDate = current.getTestDate();

        List<TestSnapshot> previousTests = new ArrayList<>();
        List<MoodSnapshot> recentMoods = new ArrayList<>();

        if (studentId != null) {
            List<Dass21Result> history = dass21ResultRepository.findByStudentIdOrderByTestDateDesc(studentId);
            if (history != null) {
                for (Dass21Result item : history) {
                    if (Objects.equals(item.getId(), dass21ResultId)) {
                        continue;
                    }
                    if (isAfterCurrentAssessment(item, currentTestDate, dass21ResultId)) {
                        continue;
                    }
                    previousTests.add(TestSnapshot.from(item));
                    if (previousTests.size() >= MAX_PREVIOUS_RESULTS) {
                        break;
                    }
                }
            }

            if (moodLogRepository != null) {
                List<MoodLog> moodLogs = currentTestDate != null
                        ? moodLogRepository.findTop7ByStudentIdAndLogTimeLessThanEqualOrderByLogTimeDesc(studentId, currentTestDate)
                        : moodLogRepository.findTop7ByStudentIdOrderByLogTimeDesc(studentId);
                if (moodLogs != null) {
                    for (MoodLog moodLog : moodLogs) {
                        if (currentTestDate != null && moodLog.getLogTime() != null
                                && moodLog.getLogTime().isAfter(currentTestDate)) {
                            continue;
                        }
                        recentMoods.add(MoodSnapshot.from(moodLog));
                        if (recentMoods.size() >= MAX_MOOD_LOGS) {
                            break;
                        }
                    }
                }
            }
        }

        return new AnonymizedContext(TestSnapshot.from(current), previousTests, recentMoods);
    }

    private boolean isAfterCurrentAssessment(Dass21Result candidate, OffsetDateTime currentTestDate, Long currentId) {
        if (currentTestDate == null || candidate.getTestDate() == null) {
            return false;
        }
        if (candidate.getTestDate().isAfter(currentTestDate)) {
            return true;
        }
        return candidate.getTestDate().isEqual(currentTestDate)
                && currentId != null
                && candidate.getId() != null
                && candidate.getId() > currentId;
    }

    private AnalysisPayload callLlmOrFallback(AnonymizedContext context) {
        if (apiKey.isBlank()) {
            return buildFallbackPayload(context);
        }

        try {
            String prompt = buildAnonymizedPrompt(context);
            String rawText = invokeLlmEndpoint(prompt);
            AnalysisPayload parsed = parseLlmPayload(rawText);
            if (parsed != null) {
                return parsed;
            }
            log.warn("LLM phản hồi không đúng cấu trúc JSON kỳ vọng cho kết quả DASS-21 #{}, chuyển sang Fallback.",
                    context.current().resultId());
        } catch (Exception ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.warn("Gọi LLM phân tích DASS-21 #{} thất bại ({}), chuyển sang Fallback.",
                    context.current().resultId(), redactSecret(ex.getMessage()));
        }

        return buildFallbackPayload(context);
    }

    private String redactSecret(String message) {
        if (message == null || apiKey.isBlank()) {
            return message;
        }
        return message.replace(apiKey, "[REDACTED]");
    }

    private String invokeLlmEndpoint(String prompt) throws Exception {
        boolean isOpenAiStyle = !apiUrl.isBlank()
                && !apiUrl.contains("generativelanguage.googleapis.com");

        String endpoint = resolveEndpointUrl();
        String requestBody = isOpenAiStyle
                ? buildOpenAiRequestBody(prompt)
                : buildGeminiRequestBody(prompt);

        HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/json");

        if (isOpenAiStyle) {
            reqBuilder.header("Authorization", "Bearer " + apiKey);
        } else {
            reqBuilder.header("x-goog-api-key", apiKey);
        }

        HttpResponse<String> response = httpClient.send(
                reqBuilder.POST(HttpRequest.BodyPublishers.ofString(requestBody)).build(),
                HttpResponse.BodyHandlers.ofString()
        );

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("HTTP " + response.statusCode());
        }

        return extractAssistantText(response.body(), isOpenAiStyle);
    }

    private String resolveEndpointUrl() {
        if (!apiUrl.isBlank()) {
            return apiUrl;
        }
        return String.format(GEMINI_URL_TEMPLATE, model);
    }

    private String buildGeminiRequestBody(String prompt) {
        Map<String, Object> generationConfig = new LinkedHashMap<>();
        generationConfig.put("temperature", 0.3);
        generationConfig.put("responseMimeType", "application/json");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("contents", List.of(
                Map.of("parts", List.of(Map.of("text", prompt)))
        ));
        body.put("generationConfig", generationConfig);
        return jsonMapper.writeValueAsString(body);
    }

    private String buildOpenAiRequestBody(String prompt) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("temperature", 0.3);
        body.put("messages", List.of(
                Map.of("role", "system", "content", "Bạn là trợ lý sàng lọc sức khỏe tâm thần đại học. Luôn trả lời bằng JSON hợp lệ."),
                Map.of("role", "user", "content", prompt)
        ));
        return jsonMapper.writeValueAsString(body);
    }

    private String extractAssistantText(String responseBody, boolean isOpenAiStyle) {
        if (responseBody == null || responseBody.isBlank()) {
            return null;
        }
        JsonNode root = jsonMapper.readTree(responseBody);
        if (isOpenAiStyle) {
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            return content.isString() ? content.asString() : null;
        }
        JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
        if (textNode.isString()) {
            return textNode.asString();
        }
        if (root.has("overview")) {
            return responseBody;
        }
        return null;
    }

    private AnalysisPayload parseLlmPayload(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return null;
        }
        String cleaned = stripMarkdownCodeFences(rawText.trim());
        JsonNode node = jsonMapper.readTree(cleaned);

        String overview = textValue(node, "overview");
        String emotionalTrend = textValue(node, "emotionalTrend");
        String selfCareAdvice = textValue(node, "selfCareAdvice");
        String recommendationLevel = textValue(node, "recommendationLevel");

        if (overview == null || emotionalTrend == null || selfCareAdvice == null || recommendationLevel == null) {
            return null;
        }
        String normalizedLevel = recommendationLevel.trim().toUpperCase(Locale.ROOT);
        if (!VALID_RECOMMENDATION_LEVELS.contains(normalizedLevel)) {
            return null;
        }

        return new AnalysisPayload(overview, emotionalTrend, selfCareAdvice, normalizedLevel, false);
    }

    private String stripMarkdownCodeFences(String text) {
        if (text.startsWith("```")) {
            int firstNewline = text.indexOf('\n');
            int lastFence = text.lastIndexOf("```");
            if (firstNewline >= 0 && lastFence > firstNewline) {
                return text.substring(firstNewline + 1, lastFence).trim();
            }
        }
        return text;
    }

    private String textValue(JsonNode node, String fieldName) {
        JsonNode child = node.path(fieldName);
        if (!child.isString()) {
            return null;
        }
        String val = child.asString().trim();
        return val.isEmpty() ? null : val;
    }

    /**
     * Xây dựng prompt tuyệt đối KHÔNG chứa bất kỳ PII nào (không tên, không MSSV, không email, không SĐT).
     */
    String buildAnonymizedPrompt(AnonymizedContext context) {
        TestSnapshot cur = context.current();
        StringBuilder sb = new StringBuilder();
        sb.append("Bạn là chuyên gia hỗ trợ sàng lọc tâm lý sinh viên đại học. ")
          .append("Hãy phân tích dữ liệu ẩn danh sau bằng tiếng Việt thân thiện, đồng cảm, ngắn gọn và mang tính tham khảo (không chẩn đoán y khoa).\n\n");

        sb.append("1. KẾT QUẢ DASS-21 HIỆN TẠI (đã nhân hệ số 2):\n")
          .append("- Ngày làm bài: ").append(formatDate(cur.testDate())).append('\n')
          .append("- Trầm cảm (Depression): ").append(cur.depressionScore()).append(" (").append(cur.depressionLevel()).append(")\n")
          .append("- Lo âu (Anxiety): ").append(cur.anxietyScore()).append(" (").append(cur.anxietyLevel()).append(")\n")
          .append("- Căng thẳng (Stress): ").append(cur.stressScore()).append(" (").append(cur.stressLevel()).append(")\n\n");

        sb.append("2. CÁC LẦN TEST DASS-21 LIỀN TRƯỚC (tối đa 3 lần, sắp mới -> cũ):\n");
        if (context.previousTests().isEmpty()) {
            sb.append("- Chưa có lần test nào trước đó.\n\n");
        } else {
            for (TestSnapshot prev : context.previousTests()) {
                sb.append("- ").append(formatDate(prev.testDate()))
                  .append(": Trầm cảm ").append(prev.depressionScore()).append(" (").append(prev.depressionLevel()).append("), ")
                  .append("Lo âu ").append(prev.anxietyScore()).append(" (").append(prev.anxietyLevel()).append("), ")
                  .append("Căng thẳng ").append(prev.stressScore()).append(" (").append(prev.stressLevel()).append(")\n");
            }
            sb.append('\n');
        }

        sb.append("3. NHẬT KÝ TÂM TRẠNG GẦN ĐÂY (tối đa 7 mục, thang 1-5):\n");
        if (context.recentMoods().isEmpty()) {
            sb.append("- Chưa có nhật ký tâm trạng gần đây.\n\n");
        } else {
            for (MoodSnapshot mood : context.recentMoods()) {
                sb.append("- ").append(formatDate(mood.logTime()))
                  .append(": Mức ").append(mood.moodLevel()).append("/5");
                if (mood.sanitizedNote() != null) {
                    sb.append(" | Ghi chú: ").append(mood.sanitizedNote());
                }
                sb.append('\n');
            }
            sb.append('\n');
        }

        sb.append("YÊU CẦU ĐẦU RA:\n")
          .append("Trả về DUY NHẤT một JSON object với đúng 4 khóa sau:\n")
          .append("{\n")
          .append("  \"overview\": \"Nhận xét tổng quan về 3 chỉ số hiện tại (2-3 câu)\",\n")
          .append("  \"emotionalTrend\": \"Nhận xét xu hướng so với các lần test trước và nhật ký tâm trạng (2-3 câu)\",\n")
          .append("  \"selfCareAdvice\": \"Gợi ý tự chăm sóc thực tế, nhẹ nhàng cho sinh viên (2-3 câu)\",\n")
          .append("  \"recommendationLevel\": \"OPTIONAL | RECOMMENDED | URGENT\"\n")
          .append("}\n")
          .append("Quy tắc recommendationLevel: dùng URGENT nếu có ít nhất 1 thang đo mức Nặng hoặc Rất nặng; ")
          .append("dùng RECOMMENDED nếu mức cao nhất là Vừa; dùng OPTIONAL nếu chỉ ở mức Bình thường hoặc Nhẹ.");

        return sb.toString();
    }

    AnalysisPayload buildFallbackPayload(AnonymizedContext context) {
        TestSnapshot cur = context.current();
        Dass21Severity depSev = resolveSeverity(cur.depressionLevel(), Dass21Subscale.DEPRESSION, cur.depressionScore());
        Dass21Severity anxSev = resolveSeverity(cur.anxietyLevel(), Dass21Subscale.ANXIETY, cur.anxietyScore());
        Dass21Severity strSev = resolveSeverity(cur.stressLevel(), Dass21Subscale.STRESS, cur.stressScore());
        Dass21Severity overall = Dass21Severity.maxOf(depSev, anxSev, strSev);

        String recommendationLevel = switch (overall) {
            case EXTREMELY_SEVERE, SEVERE -> LEVEL_URGENT;
            case MODERATE -> LEVEL_RECOMMENDED;
            case MILD, NORMAL -> LEVEL_OPTIONAL;
        };

        String overview = buildFallbackOverview(cur, overall, depSev, anxSev, strSev);
        String emotionalTrend = buildFallbackTrend(context);
        String selfCareAdvice = buildFallbackAdvice(overall);

        return new AnalysisPayload(overview, emotionalTrend, selfCareAdvice, recommendationLevel, true);
    }

    private String buildFallbackOverview(
            TestSnapshot cur,
            Dass21Severity overall,
            Dass21Severity depSev,
            Dass21Severity anxSev,
            Dass21Severity strSev
    ) {
        String scoreSummary = String.format(
                "Kết quả hiện tại ghi nhận Trầm cảm %d (%s), Lo âu %d (%s) và Căng thẳng %d (%s).",
                cur.depressionScore(), depSev.getLabel(),
                cur.anxietyScore(), anxSev.getLabel(),
                cur.stressScore(), strSev.getLabel()
        );
        return switch (overall) {
            case EXTREMELY_SEVERE -> scoreSummary + " Mức độ ảnh hưởng tâm lý tổng thể đang ở ngưỡng Rất nặng, bạn nên đặt lịch trao đổi sớm với Chuyên gia tâm lý của trường để được đồng hành.";
            case SEVERE -> scoreSummary + " Chỉ số đang ở mức Nặng; việc trò chuyện cùng Chuyên gia tâm lý sẽ giúp bạn tháo gỡ áp lực an toàn và kịp thời.";
            case MODERATE -> scoreSummary + " Trạng thái tâm lý đang ở mức Vừa, bạn nên chú ý theo dõi cảm xúc và cân nhắc đặt lịch tư vấn tâm lý khi cần thiết.";
            case MILD -> scoreSummary + " Có dấu hiệu căng nhẹ trong thời gian gần đây nhưng nhìn chung vẫn trong khả năng tự điều chỉnh.";
            case NORMAL -> scoreSummary + " Các chỉ số sức khỏe tinh thần hiện đều ở mức Bình thường và ổn định.";
        };
    }

    private String buildFallbackTrend(AnonymizedContext context) {
        StringBuilder sb = new StringBuilder();
        if (context.previousTests().isEmpty()) {
            sb.append("Đây là lần ghi nhận DASS-21 đầu tiên nên chưa có dữ liệu so sánh giữa các kỳ test.");
        } else {
            TestSnapshot prev = context.previousTests().get(0);
            int curTotal = context.current().totalScore();
            int prevTotal = prev.totalScore();
            int diff = curTotal - prevTotal;
            if (diff <= -4) {
                sb.append("So với lần test trước (").append(formatDate(prev.testDate()))
                  .append("), tổng điểm DASS-21 có xu hướng giảm tích cực (")
                  .append(prevTotal).append(" → ").append(curTotal).append(").");
            } else if (diff >= 4) {
                sb.append("So với lần test trước (").append(formatDate(prev.testDate()))
                  .append("), tổng điểm DASS-21 tăng lên (")
                  .append(prevTotal).append(" → ").append(curTotal)
                  .append("), cho thấy áp lực tinh thần đang gia tăng.");
            } else {
                sb.append("So với lần test trước (").append(formatDate(prev.testDate()))
                  .append("), các chỉ số DASS-21 nhìn chung duy trì tương đối ổn định (")
                  .append(prevTotal).append(" → ").append(curTotal).append(").");
            }
        }

        if (!context.recentMoods().isEmpty()) {
            double avgMood = context.recentMoods().stream()
                    .mapToInt(MoodSnapshot::moodLevel)
                    .average()
                    .orElse(0.0);
            sb.append(String.format(Locale.US,
                    " Trong %d nhật ký tâm trạng gần nhất, mức cảm xúc trung bình đạt %.1f/5.",
                    context.recentMoods().size(), avgMood));
        } else {
            sb.append(" Bạn có thể ghi thêm nhật ký tâm trạng hằng ngày để theo dõi biến động cảm xúc chi tiết hơn.");
        }
        return sb.toString();
    }

    private String buildFallbackAdvice(Dass21Severity overall) {
        return switch (overall) {
            case EXTREMELY_SEVERE, SEVERE ->
                    "Hãy ưu tiên nghỉ ngơi, chia sẻ với người tin cậy, thực hành hít thở chậm 4-7-8 khi thấy quá tải và đặt lịch tư vấn 1-1 với Chuyên gia tâm lý của nhà trường trong thời gian sớm nhất.";
            case MODERATE ->
                    "Duy trì giấc ngủ đều đặn 7-8 giờ/ngày, chia nhỏ khối lượng học tập, vận động nhẹ 20 phút mỗi ngày và cân nhắc đặt lịch tư vấn tâm lý nếu cảm xúc nặng nề kéo dài trên 1 tuần.";
            case MILD ->
                    "Hãy dành thời gian thư giãn cuối ngày, thực hành thở sâu, giảm caffeine vào buổi tối và tham khảo thêm các bài viết trong mục Cẩm nang sức khỏe tinh thần.";
            case NORMAL ->
                    "Tiếp tục duy trì nhịp sinh hoạt lành mạnh, cân bằng giữa học tập và nghỉ ngơi, đồng thời ghi nhật ký tâm trạng đều đặn để giữ sự ổn định tinh thần.";
        };
    }

    private Dass21Severity resolveSeverity(String levelLabel, Dass21Subscale subscale, int score) {
        return Dass21Severity.fromLabelOrCode(levelLabel)
                .orElseGet(() -> subscale.classify(Math.max(0, score)));
    }

    private Dass21AiAnalysis upsertAnalysis(Long dass21ResultId, AnalysisPayload payload) {
        Dass21Result resultRef = dass21ResultRepository.findById(dass21ResultId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy kết quả DASS-21 với mã ID: " + dass21ResultId));

        OffsetDateTime now = OffsetDateTime.now(clock);
        Dass21AiAnalysis entity = dass21AiAnalysisRepository.findByDass21ResultId(dass21ResultId)
                .orElseGet(() -> Dass21AiAnalysis.builder()
                        .dass21Result(resultRef)
                        .build());

        entity.setDass21Result(resultRef);
        entity.setOverview(payload.overview());
        entity.setEmotionalTrend(payload.emotionalTrend());
        entity.setSelfCareAdvice(payload.selfCareAdvice());
        entity.setRecommendationLevel(payload.recommendationLevel());
        entity.setIsFallback(payload.isFallback());
        entity.setAnalyzedAt(now);

        Dass21AiAnalysis saved = dass21AiAnalysisRepository.save(entity);
        resultRef.setAiAnalysis(saved);
        return saved;
    }

    private static TransactionTemplate createTransactionTemplate(PlatformTransactionManager transactionManager, boolean readOnly) {
        if (transactionManager == null) {
            return null;
        }
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setReadOnly(readOnly);
        return template;
    }

    private <T> T executeRead(java.util.function.Supplier<T> action) {
        if (readTransactionTemplate == null) {
            return action.get();
        }
        return readTransactionTemplate.execute(status -> action.get());
    }

    private <T> T executeWrite(java.util.function.Supplier<T> action) {
        if (writeTransactionTemplate == null) {
            return action.get();
        }
        return writeTransactionTemplate.execute(status -> action.get());
    }

    private String formatDate(OffsetDateTime dateTime) {
        if (dateTime == null) {
            return "Không rõ ngày";
        }
        return dateTime.atZoneSameInstant(VIETNAM_ZONE).format(DATE_FORMATTER);
    }

    static String sanitizeNote(String rawNote) {
        if (rawNote == null || rawNote.isBlank()) {
            return null;
        }
        String scrubbed = EMAIL_PATTERN.matcher(rawNote.trim()).replaceAll("[ẩn]");
        scrubbed = PHONE_PATTERN.matcher(scrubbed).replaceAll("[ẩn]");
        scrubbed = STUDENT_CODE_PATTERN.matcher(scrubbed).replaceAll("[ẩn]");
        if (scrubbed.length() > MAX_NOTE_LENGTH) {
            return scrubbed.substring(0, MAX_NOTE_LENGTH) + "...";
        }
        return scrubbed;
    }

    record AnonymizedContext(
            TestSnapshot current,
            List<TestSnapshot> previousTests,
            List<MoodSnapshot> recentMoods
    ) {
    }

    record TestSnapshot(
            Long resultId,
            OffsetDateTime testDate,
            int depressionScore,
            int anxietyScore,
            int stressScore,
            String depressionLevel,
            String anxietyLevel,
            String stressLevel
    ) {
        static TestSnapshot from(Dass21Result r) {
            return new TestSnapshot(
                    r.getId(),
                    r.getTestDate(),
                    r.getDepressionScore() != null ? r.getDepressionScore() : 0,
                    r.getAnxietyScore() != null ? r.getAnxietyScore() : 0,
                    r.getStressScore() != null ? r.getStressScore() : 0,
                    r.getDepressionLevel(),
                    r.getAnxietyLevel(),
                    r.getStressLevel()
            );
        }

        int totalScore() {
            return depressionScore + anxietyScore + stressScore;
        }
    }

    record MoodSnapshot(
            OffsetDateTime logTime,
            int moodLevel,
            String sanitizedNote
    ) {
        static MoodSnapshot from(MoodLog m) {
            return new MoodSnapshot(
                    m.getLogTime(),
                    m.getMoodLevel() != null ? m.getMoodLevel() : 3,
                    sanitizeNote(m.getNotes())
            );
        }
    }

    record AnalysisPayload(
            String overview,
            String emotionalTrend,
            String selfCareAdvice,
            String recommendationLevel,
            boolean isFallback
    ) {
    }
}
