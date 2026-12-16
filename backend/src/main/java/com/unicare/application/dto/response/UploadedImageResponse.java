package com.unicare.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * DTO phản hồi kết quả tải ảnh lên hệ thống lưu trữ đám mây (Cloudinary).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UploadedImageResponse {

    private String url;
    private String secureUrl;
    private String publicId;
    private String format;
    private Integer width;
    private Integer height;
    private Long bytes;
}
