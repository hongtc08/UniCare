package com.unicare.infrastructure.storage;

import com.unicare.application.dto.response.UploadedImageResponse;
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
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.concurrent.Flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CloudinaryStorageServiceImplTest {

    @Mock
    private HttpClient httpClient;

    @Mock
    private HttpResponse<String> httpResponse;

    private Clock fixedClock;
    private CloudinaryStorageServiceImpl storageService;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(Instant.ofEpochSecond(1765800000L), ZoneOffset.UTC);
        storageService = new CloudinaryStorageServiceImpl(
                httpClient,
                JsonMapper.builder().build(),
                fixedClock,
                "kppsmr1h",
                "791522648863961",
                "test_secret"
        );
    }

    @Test
    @DisplayName("Upload ảnh lên Cloudinary thành công: gửi đúng URL, chữ ký SHA-1 và trả về UploadedImageResponse")
    void uploadImage_Success() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "breathing.png",
                "image/png",
                "fake-png-bytes".getBytes(StandardCharsets.UTF_8)
        );

        String cloudinaryJson = """
                {
                  "public_id": "unicare/handbooks/breathing_abc",
                  "url": "http://res.cloudinary.com/kppsmr1h/image/upload/v1/unicare/handbooks/breathing_abc.png",
                  "secure_url": "https://res.cloudinary.com/kppsmr1h/image/upload/v1/unicare/handbooks/breathing_abc.png",
                  "format": "png",
                  "width": 800,
                  "height": 600,
                  "bytes": 14
                }
                """;

        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn(cloudinaryJson);
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenReturn(httpResponse);

        UploadedImageResponse result = storageService.uploadImage(file, "unicare/handbooks");

        assertThat(result.getSecureUrl()).isEqualTo("https://res.cloudinary.com/kppsmr1h/image/upload/v1/unicare/handbooks/breathing_abc.png");
        assertThat(result.getUrl()).isEqualTo(result.getSecureUrl());
        assertThat(result.getPublicId()).isEqualTo("unicare/handbooks/breathing_abc");
        assertThat(result.getFormat()).isEqualTo("png");
        assertThat(result.getWidth()).isEqualTo(800);
        assertThat(result.getHeight()).isEqualTo(600);
        assertThat(result.getBytes()).isEqualTo(14L);

        ArgumentCaptor<HttpRequest> requestCaptor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(requestCaptor.capture(), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any());

        HttpRequest sentRequest = requestCaptor.getValue();
        assertThat(sentRequest.uri().toString()).isEqualTo("https://api.cloudinary.com/v1_1/kppsmr1h/image/upload");

        String bodyString = readBodyAsString(sentRequest);
        String expectedToSign = "folder=unicare/handbooks&timestamp=1765800000test_secret";
        byte[] digest = MessageDigest.getInstance("SHA-1").digest(expectedToSign.getBytes(StandardCharsets.UTF_8));
        String expectedSignature = HexFormat.of().formatHex(digest);

        assertThat(bodyString).contains("name=\"api_key\"\r\n\r\n791522648863961");
        assertThat(bodyString).contains("name=\"timestamp\"\r\n\r\n1765800000");
        assertThat(bodyString).contains("name=\"folder\"\r\n\r\nunicare/handbooks");
        assertThat(bodyString).contains("name=\"signature\"\r\n\r\n" + expectedSignature);
        assertThat(bodyString).contains("filename=\"breathing.png\"");
    }

    @Test
    @DisplayName("Upload ảnh thất bại khi file rỗng, sai định dạng, vượt quá 10MB hoặc thiếu cấu hình")
    void uploadImage_ValidationErrors() {
        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.png", "image/png", new byte[0]);
        assertThatThrownBy(() -> storageService.uploadImage(emptyFile, "unicare/handbooks"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("chọn tệp hình ảnh");

        assertThatThrownBy(() -> storageService.uploadImage(null, "unicare/handbooks"))
                .isInstanceOf(BadRequestException.class);

        MockMultipartFile pdfFile = new MockMultipartFile("file", "doc.pdf", "application/pdf", "pdf".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> storageService.uploadImage(pdfFile, "unicare/handbooks"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("JPG, PNG, WEBP hoặc GIF");

        MockMultipartFile oversizedFile = new MockMultipartFile(
                "file", "huge.jpg", "image/jpeg", new byte[10 * 1024 * 1024 + 1]);
        assertThatThrownBy(() -> storageService.uploadImage(oversizedFile, "unicare/handbooks"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("10MB");

        CloudinaryStorageServiceImpl unconfigured = new CloudinaryStorageServiceImpl(
                httpClient, JsonMapper.builder().build(), fixedClock, "", "", "");
        MockMultipartFile validFile = new MockMultipartFile("file", "ok.jpg", "image/jpeg", new byte[]{1, 2, 3});
        assertThatThrownBy(() -> unconfigured.uploadImage(validFile, "unicare/handbooks"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("chưa cấu hình Cloudinary");
    }

    @Test
    @DisplayName("Upload ảnh thất bại khi Cloudinary trả về HTTP lỗi hoặc lỗi kết nối")
    void uploadImage_RemoteFailures() throws Exception {
        MockMultipartFile validFile = new MockMultipartFile("file", "ok.webp", "image/webp", new byte[]{1, 2, 3});

        when(httpResponse.statusCode()).thenReturn(401);
        when(httpResponse.body()).thenReturn("{\"error\":{\"message\":\"Invalid Signature\"}}");
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenReturn(httpResponse);

        assertThatThrownBy(() -> storageService.uploadImage(validFile, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cloudinary thất bại");

        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenThrow(new IOException("Connection reset"));

        assertThatThrownBy(() -> storageService.uploadImage(validFile, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Không thể kết nối");
    }

    private String readBodyAsString(HttpRequest request) {
        HttpRequest.BodyPublisher publisher = request.bodyPublisher().orElseThrow();
        StringBuilder sb = new StringBuilder();
        publisher.subscribe(new Flow.Subscriber<>() {
            @Override
            public void onSubscribe(Flow.Subscription subscription) {
                subscription.request(Long.MAX_VALUE);
            }

            @Override
            public void onNext(ByteBuffer item) {
                sb.append(StandardCharsets.UTF_8.decode(item));
            }

            @Override
            public void onError(Throwable throwable) {
                throw new AssertionError(throwable);
            }

            @Override
            public void onComplete() {
            }
        });
        return sb.toString();
    }
}
