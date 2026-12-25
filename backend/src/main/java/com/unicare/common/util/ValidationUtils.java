package com.unicare.common.util;

import com.unicare.common.exception.BadRequestException;
import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;
import java.util.Set;

public final class ValidationUtils {

    public static final long MAX_IMAGE_SIZE_BYTES = 10L * 1024L * 1024L;

    /**
     * Regex chuẩn mã thẻ BHYT tại Việt Nam:
     * - Mẫu mới: đúng 10 chữ số hoặc 12 chữ số định danh cá nhân/CCCD
     * - Mẫu cũ: 15 ký tự gồm 2 chữ cái đầu và 13 chữ số
     */
    public static final String BHYT_CARD_NUMBER_REGEX = "^(?:\\d{10}|\\d{12}|[A-Z]{2}\\d{13})$";

    private ValidationUtils() {
    }

    public static String cleanSearch(String search) {
        return search == null ? "" : search.trim();
    }

    public static String requireBoundedText(String value, int maxLength, String fieldLabel) {
        String cleaned = value != null ? value.trim() : "";
        if (cleaned.isEmpty()) {
            throw new BadRequestException(fieldLabel + " không được để trống");
        }
        if (cleaned.length() > maxLength) {
            throw new BadRequestException(fieldLabel + " không được vượt quá " + maxLength + " ký tự");
        }
        return cleaned;
    }

    public static String optionalBoundedText(String value, int maxLength, String fieldLabel) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return requireBoundedText(value, maxLength, fieldLabel);
    }

    public static String validateImageFile(
            MultipartFile file,
            Set<String> allowedTypes,
            long maxBytes,
            String allowedFormatLabel
    ) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Vui lòng chọn tệp hình ảnh để tải lên");
        }
        if (file.getSize() > maxBytes) {
            throw new BadRequestException("Kích thước ảnh không được vượt quá 10MB");
        }
        String rawType = file.getContentType();
        String normalized = rawType != null ? rawType.trim().toLowerCase(Locale.ROOT) : "";
        if (!allowedTypes.contains(normalized)) {
            throw new BadRequestException("Chỉ hỗ trợ tệp hình ảnh định dạng " + allowedFormatLabel);
        }
        return "image/jpg".equals(normalized) ? "image/jpeg" : normalized;
    }

    public static String requireValidBhytCardNumber(String cardNumber) {
        String cleaned = cardNumber != null ? cardNumber.trim().toUpperCase() : "";
        if (cleaned.isEmpty()) {
            throw new BadRequestException("Mã thẻ BHYT không được để trống");
        }
        if (!cleaned.matches(BHYT_CARD_NUMBER_REGEX)) {
            throw new BadRequestException(
                    "Mã thẻ BHYT không đúng định dạng chuẩn Việt Nam (gồm 10 chữ số, 12 chữ số định danh cá nhân/CCCD hoặc 15 ký tự: 2 chữ cái đầu và 13 chữ số)");
        }
        return cleaned;
    }
}
