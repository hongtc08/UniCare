package com.unicare.application.service;

import com.unicare.application.dto.response.UploadedImageResponse;
import org.springframework.web.multipart.MultipartFile;

/**
 * Dịch vụ lưu trữ hình ảnh dùng chung cho các phân hệ (Cẩm nang, Thẻ BHYT...).
 */
public interface ImageStorageService {

    /**
     * Tải lên tệp hình ảnh vào thư mục chỉ định và trả về thông tin ảnh đã lưu.
     *
     * @param file   tệp hình ảnh multipart
     * @param folder tên thư mục lưu trữ đích (tùy chọn)
     * @return thông tin ảnh sau khi tải lên thành công
     */
    UploadedImageResponse uploadImage(MultipartFile file, String folder);
}
