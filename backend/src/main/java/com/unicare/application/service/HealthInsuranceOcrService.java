package com.unicare.application.service;

import com.unicare.application.dto.response.HealthInsuranceExtractionResponse;
import org.springframework.web.multipart.MultipartFile;

/**
 * Dịch vụ đọc và trích xuất thông tin thẻ BHYT từ hình ảnh (dự phòng khi quét QR thất bại).
 */
public interface HealthInsuranceOcrService {

    /**
     * Trích xuất thông tin thẻ BHYT từ ảnh chụp tải lên.
     *
     * @param file tệp hình ảnh thẻ BHYT
     * @return thông tin thẻ đã nhận diện
     */
    HealthInsuranceExtractionResponse extractFromImage(MultipartFile file);
}
