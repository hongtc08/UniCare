package com.unicare.infrastructure.storage;

import com.unicare.application.dto.response.UploadedImageResponse;
import com.unicare.application.service.ImageStorageService;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.util.ValidationUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;

@Service
@Slf4j
public class CloudinaryStorageServiceImpl implements ImageStorageService {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);
    private static final String UPLOAD_URL_TEMPLATE = "https://api.cloudinary.com/v1_1/%s/image/upload";
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg",
            "image/jpg",
            "image/png",
            "image/webp",
            "image/gif"
    );

    private final HttpClient httpClient;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final String cloudName;
    private final String apiKey;
    private final String apiSecret;

    @Autowired
    public CloudinaryStorageServiceImpl(
            @Value("${app.cloudinary.cloud-name:${CLOUDINARY_CLOUD_NAME:}}") String cloudName,
            @Value("${app.cloudinary.api-key:${CLOUDINARY_API_KEY:}}") String apiKey,
            @Value("${app.cloudinary.api-secret:${CLOUDINARY_API_SECRET:}}") String apiSecret
    ) {
        this(
                HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build(),
                JsonMapper.builder().build(),
                Clock.systemUTC(),
                cloudName,
                apiKey,
                apiSecret
        );
    }

    public CloudinaryStorageServiceImpl(
            HttpClient httpClient,
            JsonMapper jsonMapper,
            Clock clock,
            String cloudName,
            String apiKey,
            String apiSecret
    ) {
        this.httpClient = httpClient;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
        this.cloudName = cloudName != null ? cloudName.trim() : "";
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.apiSecret = apiSecret != null ? apiSecret.trim() : "";
    }

    @Override
    public UploadedImageResponse uploadImage(MultipartFile file, String folder) {
        ValidationUtils.validateImageFile(
                file, ALLOWED_CONTENT_TYPES, ValidationUtils.MAX_IMAGE_SIZE_BYTES, "JPG, PNG, WEBP hoặc GIF");
        validateConfiguration();

        byte[] fileBytes;
        try {
            fileBytes = file.getBytes();
        } catch (IOException ex) {
            log.error("Không thể đọc dữ liệu tệp hình ảnh tải lên", ex);
            throw new BadRequestException("Không thể đọc tệp hình ảnh tải lên");
        }

        String cleanFolder = folder != null ? folder.trim() : "";
        long timestamp = clock.instant().getEpochSecond();
        String signature = generateSignature(cleanFolder, timestamp);

        String boundary = "----UniCareBoundary" + UUID.randomUUID().toString().replace("-", "");
        byte[] multipartBody = buildMultipartBody(boundary, file, fileBytes, cleanFolder, timestamp, signature);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(String.format(UPLOAD_URL_TEMPLATE, cloudName)))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(multipartBody))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.error("Cloudinary trả về mã lỗi HTTP {}: {}", response.statusCode(), response.body());
                throw new BadRequestException("Tải ảnh lên Cloudinary thất bại. Vui lòng thử lại sau");
            }
            return parseUploadResponse(response.body());
        } catch (BadRequestException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.error("Quá trình tải ảnh lên Cloudinary bị gián đoạn", ex);
            throw new BadRequestException("Quá trình tải ảnh lên Cloudinary bị gián đoạn");
        } catch (IOException ex) {
            log.error("Lỗi kết nối tới Cloudinary khi tải ảnh", ex);
            throw new BadRequestException("Không thể kết nối tới dịch vụ lưu trữ ảnh Cloudinary");
        }
    }

    private void validateConfiguration() {
        if (cloudName.isBlank() || apiKey.isBlank() || apiSecret.isBlank()) {
            throw new BadRequestException("Hệ thống chưa cấu hình Cloudinary để lưu trữ hình ảnh");
        }
    }

    // Ký các tham số upload theo thứ tự alphabet (folder, timestamp) + api_secret bằng SHA-256 theo chuẩn Cloudinary
    private String generateSignature(String folder, long timestamp) {
        StringBuilder payloadToSign = new StringBuilder();
        if (!folder.isBlank()) {
            payloadToSign.append("folder=").append(folder).append("&");
        }
        payloadToSign.append("timestamp=").append(timestamp).append(apiSecret);

        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] digest = sha256.digest(payloadToSign.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Thuật toán SHA-256 không khả dụng", ex);
        }
    }

    private byte[] buildMultipartBody(
            String boundary,
            MultipartFile file,
            byte[] fileBytes,
            String folder,
            long timestamp,
            String signature
    ) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            writeFormField(out, boundary, "api_key", apiKey);
            writeFormField(out, boundary, "timestamp", String.valueOf(timestamp));
            writeFormField(out, boundary, "signature", signature);
            if (!folder.isBlank()) {
                writeFormField(out, boundary, "folder", folder);
            }

            String originalFilename = file.getOriginalFilename();
            String safeFilename = (originalFilename == null || originalFilename.isBlank())
                    ? "image.jpg"
                    : originalFilename.replace("\"", "").replace("\r", "").replace("\n", "");
            String contentType = (file.getContentType() != null && !file.getContentType().isBlank())
                    ? file.getContentType().trim()
                    : "application/octet-stream";

            out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(("Content-Disposition: form-data; name=\"file\"; filename=\"" + safeFilename + "\"\r\n")
                    .getBytes(StandardCharsets.UTF_8));
            out.write(("Content-Type: " + contentType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(fileBytes);
            out.write("\r\n".getBytes(StandardCharsets.UTF_8));
            out.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Không thể đóng gói dữ liệu tải ảnh", ex);
        }
    }

    private void writeFormField(ByteArrayOutputStream out, String boundary, String name, String value) throws IOException {
        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(value.getBytes(StandardCharsets.UTF_8));
        out.write("\r\n".getBytes(StandardCharsets.UTF_8));
    }

    private UploadedImageResponse parseUploadResponse(String responseBody) {
        try {
            JsonNode root = jsonMapper.readTree(responseBody);
            String secureUrl = textOrNull(root, "secure_url");
            String url = textOrNull(root, "url");
            String effectiveSecureUrl = secureUrl != null ? secureUrl : url;
            if (effectiveSecureUrl == null || effectiveSecureUrl.isBlank()) {
                log.error("Phản hồi Cloudinary không chứa đường dẫn ảnh: {}", responseBody);
                throw new BadRequestException("Phản hồi từ Cloudinary không hợp lệ");
            }
            return UploadedImageResponse.builder()
                    .url(effectiveSecureUrl)
                    .secureUrl(effectiveSecureUrl)
                    .publicId(textOrNull(root, "public_id"))
                    .format(textOrNull(root, "format"))
                    .width(intOrNull(root, "width"))
                    .height(intOrNull(root, "height"))
                    .bytes(longOrNull(root, "bytes"))
                    .build();
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Không thể phân tích JSON phản hồi từ Cloudinary: {}", responseBody, ex);
            throw new BadRequestException("Không thể đọc kết quả tải ảnh từ Cloudinary");
        }
    }

    private String textOrNull(JsonNode root, String field) {
        JsonNode node = root.get(field);
        return (node != null && !node.isNull()) ? node.asString() : null;
    }

    private Integer intOrNull(JsonNode root, String field) {
        JsonNode node = root.get(field);
        return (node != null && node.isNumber()) ? node.asInt() : null;
    }

    private Long longOrNull(JsonNode root, String field) {
        JsonNode node = root.get(field);
        return (node != null && node.isNumber()) ? node.asLong() : null;
    }
}
