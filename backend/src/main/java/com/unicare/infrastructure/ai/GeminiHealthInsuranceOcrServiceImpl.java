package com.unicare.infrastructure.ai;

import com.unicare.application.dto.response.HealthInsuranceExtractionResponse;
import com.unicare.application.service.HealthInsuranceOcrService;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.util.ValidationUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@Slf4j
public class GeminiHealthInsuranceOcrServiceImpl implements HealthInsuranceOcrService {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(25);
    private static final String DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite";
    private static final String GEMINI_URL_TEMPLATE =
            "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent";
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg",
            "image/jpg",
            "image/png",
            "image/webp"
    );
    private static final List<DateTimeFormatter> DATE_FORMATTERS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("d/M/yyyy"),
            DateTimeFormatter.ofPattern("d-M-yyyy")
    );

    private static final String EXTRACTION_PROMPT = """
            Hãy đọc hình ảnh thẻ Bảo hiểm Y tế (BHYT) Việt Nam hoặc ảnh chụp thẻ BHYT trên ứng dụng VssID.
            Trích xuất chính xác các thông tin sau và trả về DUY NHẤT một đối tượng JSON hợp lệ (không thêm giải thích):
            {
              "cardNumber": "CHỈ lấy đúng dòng Mã số thẻ BHYT (10 chữ số, 12 chữ số định danh cá nhân/CCCD hoặc 15 ký tự gồm 2 chữ cái đầu và 13 chữ số như SV479..., viết liền không khoảng trắng). Trả về null nếu không đọc được",
              "effectiveDate": "Ngày bắt đầu hiệu lực tại dòng 'Giá trị sử dụng: từ ngày...' (định dạng YYYY-MM-DD; lưu ý KHÔNG lấy ngày sinh, ngày ký hay thời điểm đủ 5 năm liên tục; trả về null nếu không có)",
              "expirationDate": "Ngày hết hạn tại dòng 'đến ngày...' (định dạng YYYY-MM-DD; trả về null nếu thẻ BHYT điện tử VssID không ghi ngày hết hạn)",
              "initialHospital": "Nơi ĐK KCB ban đầu (tối đa 150 ký tự, hoặc null nếu không đọc được)",
              "issueAt": "Nơi cấp, đổi thẻ BHYT hoặc cơ quan BHXH cấp (tối đa 150 ký tự, hoặc null nếu không có)"
            }
            """;

    private final HttpClient httpClient;
    private final JsonMapper jsonMapper;
    private final String apiKey;
    private final String model;
    private final String apiUrl;

    @Autowired
    public GeminiHealthInsuranceOcrServiceImpl(
            @Value("${app.ai.api-key:${UNICARE_AI_API_KEY:}}") String apiKey,
            @Value("${app.ai.model:${UNICARE_AI_MODEL:" + DEFAULT_GEMINI_MODEL + "}}") String model,
            @Value("${app.ai.api-url:${UNICARE_AI_API_URL:}}") String apiUrl
    ) {
        this(
                HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build(),
                JsonMapper.builder().build(),
                apiKey,
                model,
                apiUrl
        );
    }

    public GeminiHealthInsuranceOcrServiceImpl(
            HttpClient httpClient,
            JsonMapper jsonMapper,
            String apiKey,
            String model,
            String apiUrl
    ) {
        this.httpClient = httpClient;
        this.jsonMapper = jsonMapper;
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.model = (model != null && !model.isBlank()) ? model.trim() : DEFAULT_GEMINI_MODEL;
        this.apiUrl = apiUrl != null ? apiUrl.trim() : "";
    }

    @Override
    public HealthInsuranceExtractionResponse extractFromImage(MultipartFile file) {
        String normalizedMimeType = ValidationUtils.validateImageFile(
                file, ALLOWED_CONTENT_TYPES, ValidationUtils.MAX_IMAGE_SIZE_BYTES, "JPG, PNG hoặc WEBP");
        if (apiKey.isBlank()) {
            throw new BadRequestException("Hệ thống chưa cấu hình khóa API AI để đọc ảnh thẻ BHYT");
        }

        byte[] imageBytes;
        try {
            imageBytes = file.getBytes();
        } catch (IOException ex) {
            log.error("Không thể đọc dữ liệu ảnh thẻ BHYT tải lên", ex);
            throw new BadRequestException("Không thể đọc tệp ảnh thẻ BHYT");
        }

        String requestBody = buildGeminiRequestBody(normalizedMimeType, Base64.getEncoder().encodeToString(imageBytes));
        String endpoint = apiUrl.isBlank() ? String.format(GEMINI_URL_TEMPLATE, model) : apiUrl;

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.error("Gemini Vision trả về mã lỗi HTTP {}: {}", response.statusCode(), response.body());
                throw new BadRequestException("Không thể đọc thông tin từ ảnh thẻ BHYT lúc này. Vui lòng thử lại hoặc nhập thủ công");
            }
            return parseGeminiResponse(response.body());
        } catch (BadRequestException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.error("Quá trình đọc ảnh thẻ BHYT bằng AI bị gián đoạn", ex);
            throw new BadRequestException("Quá trình đọc ảnh thẻ BHYT bằng AI bị gián đoạn");
        } catch (IOException ex) {
            log.error("Lỗi kết nối tới Gemini Vision khi đọc ảnh thẻ BHYT", ex);
            throw new BadRequestException("Không thể kết nối tới dịch vụ AI đọc ảnh thẻ BHYT");
        }
    }

    private String buildGeminiRequestBody(String mimeType, String base64Data) {
        Map<String, Object> inlineData = new LinkedHashMap<>();
        inlineData.put("mime_type", mimeType);
        inlineData.put("data", base64Data);

        Map<String, Object> generationConfig = new LinkedHashMap<>();
        generationConfig.put("temperature", 0.1);
        generationConfig.put("responseMimeType", "application/json");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("contents", List.of(
                Map.of("parts", List.of(
                        Map.of("text", EXTRACTION_PROMPT),
                        Map.of("inline_data", inlineData)
                ))
        ));
        body.put("generationConfig", generationConfig);

        try {
            return jsonMapper.writeValueAsString(body);
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể đóng gói yêu cầu gửi Gemini Vision", ex);
        }
    }

    private HealthInsuranceExtractionResponse parseGeminiResponse(String responseBody) {
        try {
            JsonNode root = jsonMapper.readTree(responseBody);
            JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
            String rawText = (!textNode.isMissingNode() && !textNode.isNull()) ? textNode.asString() : null;
            if (rawText == null || rawText.isBlank()) {
                throw new BadRequestException("AI không nhận diện được nội dung từ ảnh thẻ BHYT");
            }

            String cleanedJson = stripCodeFence(rawText);
            JsonNode extracted = jsonMapper.readTree(cleanedJson);

            String cardNumber = normalizeCardNumber(textOrNull(extracted, "cardNumber"));
            LocalDate effectiveDate = parseOptionalDate(textOrNull(extracted, "effectiveDate"));
            LocalDate expirationDate = parseOptionalDate(textOrNull(extracted, "expirationDate"));
            String initialHospital = truncateBounded(textOrNull(extracted, "initialHospital"), 150);
            String issueAt = truncateBounded(textOrNull(extracted, "issueAt"), 150);

            if (cardNumber == null && effectiveDate == null && expirationDate == null
                    && initialHospital == null && issueAt == null) {
                throw new BadRequestException(
                        "Không đọc được thông tin từ ảnh thẻ BHYT. Vui lòng chụp lại ảnh rõ nét hơn hoặc nhập thủ công");
            }

            return HealthInsuranceExtractionResponse.builder()
                    .cardNumber(cardNumber)
                    .effectiveDate(effectiveDate)
                    .expirationDate(expirationDate)
                    .initialHospital(initialHospital)
                    .issueAt(issueAt)
                    .build();
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Không thể phân tích kết quả JSON từ Gemini Vision: {}", responseBody, ex);
            throw new BadRequestException("Không thể phân tích thông tin thẻ BHYT từ ảnh. Vui lòng thử ảnh rõ nét hơn");
        }
    }

    private String stripCodeFence(String rawText) {
        String trimmed = rawText.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline >= 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            int lastFence = trimmed.lastIndexOf("```");
            if (lastFence >= 0) {
                trimmed = trimmed.substring(0, lastFence);
            }
        }
        return trimmed.trim();
    }

    private String textOrNull(JsonNode node, String field) {
        JsonNode valueNode = node.get(field);
        if (valueNode == null || valueNode.isNull()) {
            return null;
        }
        String text = valueNode.asString().trim();
        return (text.isEmpty() || "null".equalsIgnoreCase(text)) ? null : text;
    }

    private String normalizeCardNumber(String rawCardNumber) {
        if (rawCardNumber == null) {
            return null;
        }
        String compact = rawCardNumber.replaceAll("[\\s-]+", "").toUpperCase(Locale.ROOT);
        if (compact.isEmpty() || !compact.matches(ValidationUtils.BHYT_CARD_NUMBER_REGEX)) {
            return null;
        }
        return compact;
    }

    private LocalDate parseOptionalDate(String rawDate) {
        if (rawDate == null) {
            return null;
        }
        for (DateTimeFormatter formatter : DATE_FORMATTERS) {
            try {
                return LocalDate.parse(rawDate, formatter);
            } catch (DateTimeParseException ignored) {
                // Thử định dạng tiếp theo
            }
        }
        return null;
    }

    private String truncateBounded(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
