package com.unicare.infrastructure.ai;

import com.unicare.application.dto.response.HealthInsuranceExtractionResponse;
import com.unicare.common.exception.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GeminiHealthInsuranceOcrServiceImplTest {

    @Mock
    private HttpClient httpClient;

    @Mock
    private HttpResponse<String> httpResponse;

    private GeminiHealthInsuranceOcrServiceImpl ocrService;

    @BeforeEach
    void setUp() {
        ocrService = new GeminiHealthInsuranceOcrServiceImpl(
                httpClient,
                JsonMapper.builder().build(),
                "test-api-key",
                "gemini-3.5-flash-lite",
                ""
        );
    }

    @Test
    @DisplayName("Trích xuất thông tin thẻ BHYT từ ảnh thành công với ngày định dạng ISO yyyy-MM-dd")
    void extractFromImage_Success_IsoDates() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "bhyt.jpg", "image/jpeg", "fake-jpg-bytes".getBytes(StandardCharsets.UTF_8));

        String geminiBody = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\\"cardNumber\\": \\"sv 4791234567890\\", \\"effectiveDate\\": \\"2026-01-01\\", \\"expirationDate\\": \\"2026-12-31\\", \\"initialHospital\\": \\"Bệnh viện Đa khoa Khu vực Thủ Đức\\", \\"issueAt\\": \\"BHXH TP. Thủ Đức\\"}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """;

        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn(geminiBody);
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenReturn(httpResponse);

        HealthInsuranceExtractionResponse result = ocrService.extractFromImage(file);

        assertThat(result.getCardNumber()).isEqualTo("SV4791234567890");
        assertThat(result.getEffectiveDate()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(result.getExpirationDate()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(result.getInitialHospital()).isEqualTo("Bệnh viện Đa khoa Khu vực Thủ Đức");
        assertThat(result.getIssueAt()).isEqualTo("BHXH TP. Thủ Đức");
    }

    @Test
    @DisplayName("Trích xuất thành công khi Gemini bọc JSON trong code fence và dùng ngày dd/MM/yyyy")
    void extractFromImage_Success_CodeFenceAndVnDateFormat() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "vssid.png", "image/png", "fake-png".getBytes(StandardCharsets.UTF_8));

        String innerJsonWithFence = """
                ```json
                {
                  "cardNumber": "0791234567",
                  "effectiveDate": "01/09/2026",
                  "expirationDate": "31/08/2027",
                  "initialHospital": "BV Quận Thủ Đức",
                  "issueAt": null
                }
                ```""";
        String geminiBody = JsonMapper.builder().build().writeValueAsString(
                java.util.Map.of("candidates", java.util.List.of(
                        java.util.Map.of("content", java.util.Map.of(
                                "parts", java.util.List.of(java.util.Map.of("text", innerJsonWithFence))
                        ))
                ))
        );

        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn(geminiBody);
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenReturn(httpResponse);

        HealthInsuranceExtractionResponse result = ocrService.extractFromImage(file);

        assertThat(result.getCardNumber()).isEqualTo("0791234567");
        assertThat(result.getEffectiveDate()).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(result.getExpirationDate()).isEqualTo(LocalDate.of(2027, 8, 31));
        assertThat(result.getInitialHospital()).isEqualTo("BV Quận Thủ Đức");
        assertThat(result.getIssueAt()).isNull();
    }

    @Test
    @DisplayName("Từ chối khi file rỗng, sai MIME, quá 10MB, thiếu API key hoặc Gemini trả lỗi")
    void extractFromImage_ValidationAndRemoteFailures() throws Exception {
        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.png", "image/png", new byte[0]);
        assertThatThrownBy(() -> ocrService.extractFromImage(emptyFile))
                .isInstanceOf(BadRequestException.class);

        MockMultipartFile txtFile = new MockMultipartFile("file", "note.txt", "text/plain", "hello".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> ocrService.extractFromImage(txtFile))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("JPG, PNG hoặc WEBP");

        MockMultipartFile oversized = new MockMultipartFile("file", "big.jpg", "image/jpeg", new byte[10 * 1024 * 1024 + 1]);
        assertThatThrownBy(() -> ocrService.extractFromImage(oversized))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("10MB");

        GeminiHealthInsuranceOcrServiceImpl missingKeyService = new GeminiHealthInsuranceOcrServiceImpl(
                httpClient, JsonMapper.builder().build(), "", "gemini-3.5-flash-lite", "");
        MockMultipartFile validFile = new MockMultipartFile("file", "ok.webp", "image/webp", new byte[]{1, 2, 3});
        assertThatThrownBy(() -> missingKeyService.extractFromImage(validFile))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("chưa cấu hình khóa API AI");

        when(httpResponse.statusCode()).thenReturn(503);
        when(httpResponse.body()).thenReturn("Service Unavailable");
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenReturn(httpResponse);
        assertThatThrownBy(() -> ocrService.extractFromImage(validFile))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Không thể đọc thông tin");
    }

    @Test
    @DisplayName("Hỗ trợ custom apiUrl, chuẩn hóa cardNumber có gạch ngang, cắt chuỗi >150 ký tự và ngày d-M-yyyy")
    void extractFromImage_CustomUrl_NormalizationAndTruncation() throws Exception {
        GeminiHealthInsuranceOcrServiceImpl customUrlService = new GeminiHealthInsuranceOcrServiceImpl(
                httpClient, JsonMapper.builder().build(), "key", "", "https://custom-ai.local/extract");

        MockMultipartFile file = new MockMultipartFile("file", "card.jpg", "image/jpg", new byte[]{1, 2, 3});
        String longHospital = "Bệnh viện ".repeat(25);
        String innerJson = JsonMapper.builder().build().writeValueAsString(java.util.Map.of(
                "cardNumber", "sv-479 1234567890",
                "effectiveDate", "5-1-2026",
                "expirationDate", "không rõ",
                "initialHospital", longHospital,
                "issueAt", "null"
        ));
        String geminiBody = JsonMapper.builder().build().writeValueAsString(
                java.util.Map.of("candidates", java.util.List.of(
                        java.util.Map.of("content", java.util.Map.of(
                                "parts", java.util.List.of(java.util.Map.of("text", innerJson))
                        ))
                ))
        );

        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn(geminiBody);
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenReturn(httpResponse);

        HealthInsuranceExtractionResponse result = customUrlService.extractFromImage(file);

        assertThat(result.getCardNumber()).isEqualTo("SV4791234567890");
        assertThat(result.getEffectiveDate()).isEqualTo(LocalDate.of(2026, 1, 5));
        assertThat(result.getExpirationDate()).isNull();
        assertThat(result.getInitialHospital()).hasSize(150);
        assertThat(result.getIssueAt()).isNull();

        ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(captor.capture(), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any());
        assertThat(captor.getValue().uri().toString()).isEqualTo("https://custom-ai.local/extract");
    }

    @Test
    @DisplayName("Xử lý lỗi đọc file IOException, lỗi mạng, InterruptedException và JSON Gemini không hợp lệ")
    void extractFromImage_IoErrorsAndMalformedGeminiOutput() throws Exception {
        MultipartFile brokenFile = mock(MultipartFile.class);
        when(brokenFile.isEmpty()).thenReturn(false);
        when(brokenFile.getSize()).thenReturn(10L);
        when(brokenFile.getContentType()).thenReturn("image/png");
        when(brokenFile.getBytes()).thenThrow(new IOException("Read failed"));

        assertThatThrownBy(() -> ocrService.extractFromImage(brokenFile))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Không thể đọc tệp ảnh thẻ BHYT");

        MockMultipartFile validFile = new MockMultipartFile("file", "ok.png", "image/png", new byte[]{1, 2, 3});

        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenThrow(new IOException("Timeout"));
        assertThatThrownBy(() -> ocrService.extractFromImage(validFile))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Không thể kết nối");

        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenThrow(new InterruptedException("Interrupted"));
        assertThatThrownBy(() -> ocrService.extractFromImage(validFile))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("gián đoạn");
        assertThat(Thread.interrupted()).isTrue();

        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn("{\"candidates\":[]}");
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenReturn(httpResponse);
        assertThatThrownBy(() -> ocrService.extractFromImage(validFile))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("không nhận diện được");

        when(httpResponse.body()).thenReturn("{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"not-json\"}]}}]}");
        assertThatThrownBy(() -> ocrService.extractFromImage(validFile))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Không thể phân tích");

        GeminiHealthInsuranceOcrServiceImpl autowiredInstance = new GeminiHealthInsuranceOcrServiceImpl("key", " ", "");
        assertThat(autowiredInstance).isNotNull();
    }

    @Test
    @DisplayName("Chấp nhận mã BHYT 12 chữ số CCCD/định danh cá nhân và lọc bỏ chuỗi sai định dạng về null")
    void extractFromImage_Accepts12DigitsAndFiltersInvalidCardNumber() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "cccd-bhyt.jpg", "image/jpeg", "fake-jpg-bytes".getBytes(StandardCharsets.UTF_8));

        String valid12DigitBody = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\\"cardNumber\\": \\"080206000179\\", \\"effectiveDate\\": \\"2026-01-01\\", \\"expirationDate\\": \\"2026-12-31\\", \\"initialHospital\\": \\"Bệnh viện Đa khoa Khu vực Thủ Đức\\", \\"issueAt\\": \\"BHXH TP. Thủ Đức\\"}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """;

        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn(valid12DigitBody);
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenReturn(httpResponse);

        HealthInsuranceExtractionResponse validResult = ocrService.extractFromImage(file);

        assertThat(validResult.getCardNumber()).isEqualTo("080206000179");
        assertThat(validResult.getEffectiveDate()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(validResult.getExpirationDate()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(validResult.getInitialHospital()).isEqualTo("Bệnh viện Đa khoa Khu vực Thủ Đức");
        assertThat(validResult.getIssueAt()).isEqualTo("BHXH TP. Thủ Đức");

        String invalidCardBody = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\\"cardNumber\\": \\"INVALID-123\\", \\"effectiveDate\\": \\"2026-01-01\\", \\"expirationDate\\": null, \\"initialHospital\\": \\"BV Thủ Đức\\", \\"issueAt\\": null}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """;

        when(httpResponse.body()).thenReturn(invalidCardBody);
        HealthInsuranceExtractionResponse invalidCardResult = ocrService.extractFromImage(file);

        assertThat(invalidCardResult.getCardNumber()).isNull();
        assertThat(invalidCardResult.getEffectiveDate()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(invalidCardResult.getInitialHospital()).isEqualTo("BV Thủ Đức");
    }

    @Test
    @DisplayName("Ảnh thẻ điện tử VssID không in expirationDate vẫn trả về đủ 4 trường còn lại")
    void extractFromImage_VssidWithoutExpirationDate_Success() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "vssid-no-exp.png", "image/png", "fake-png".getBytes(StandardCharsets.UTF_8));

        String geminiBody = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\\"cardNumber\\": \\"SV4797938123456\\", \\"effectiveDate\\": \\"2026-01-01\\", \\"expirationDate\\": null, \\"initialHospital\\": \\"Bệnh viện Đa khoa Khu vực Thủ Đức\\", \\"issueAt\\": \\"BHXH TP. Hồ Chí Minh\\"}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """;

        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn(geminiBody);
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenReturn(httpResponse);

        HealthInsuranceExtractionResponse result = ocrService.extractFromImage(file);

        assertThat(result.getCardNumber()).isEqualTo("SV4797938123456");
        assertThat(result.getEffectiveDate()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(result.getExpirationDate()).isNull();
        assertThat(result.getInitialHospital()).isEqualTo("Bệnh viện Đa khoa Khu vực Thủ Đức");
        assertThat(result.getIssueAt()).isEqualTo("BHXH TP. Hồ Chí Minh");
    }

    @Test
    @DisplayName("Ảnh mờ hoặc không đọc được cả 5 trường sẽ ném BadRequestException")
    void extractFromImage_AllFieldsNull_ThrowsBadRequest() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "blurry.jpg", "image/jpeg", "fake-jpg-bytes".getBytes(StandardCharsets.UTF_8));

        String geminiBody = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\\"cardNumber\\": null, \\"effectiveDate\\": null, \\"expirationDate\\": null, \\"initialHospital\\": null, \\"issueAt\\": null}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """;

        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn(geminiBody);
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenReturn(httpResponse);

        assertThatThrownBy(() -> ocrService.extractFromImage(file))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Không đọc được thông tin từ ảnh thẻ BHYT");
    }
}
