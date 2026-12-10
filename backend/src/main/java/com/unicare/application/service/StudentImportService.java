package com.unicare.application.service;

import com.unicare.application.dto.response.ImportStudentsResultResponse;
import org.springframework.web.multipart.MultipartFile;

/**
 * Service nghiệp vụ Import danh sách sinh viên đầu khóa từ file Excel (.xlsx)
 * và tạo file Excel mẫu cho Phòng CTSV (UC-10.B).
 */
public interface StudentImportService {

    /**
     * Đọc file Excel (.xlsx), validate dữ liệu từng dòng và tạo tài khoản sinh viên độc lập theo từng dòng.
     */
    ImportStudentsResultResponse importStudentsFromExcel(MultipartFile file);

    /**
     * Sinh file Excel mẫu (.xlsx) đúng cấu trúc 7 cột phục vụ import sinh viên.
     */
    byte[] generateImportTemplate();
}
