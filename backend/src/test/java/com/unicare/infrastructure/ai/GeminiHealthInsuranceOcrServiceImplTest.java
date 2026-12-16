package com.unicare.infrastructure.ai;

import com.unicare.application.dto.response.HealthInsuranceExtractionResponse;
import com.unicare.common.exception.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
                "gemini-2.5-flash",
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
                httpClient, JsonMapper.builder().build(), "", "gemini-2.5-flash", "");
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
}
