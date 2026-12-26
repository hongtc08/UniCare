package com.unicare.application.service;

import com.unicare.application.dto.ImportStudentRowDto;
import com.unicare.application.dto.response.ImportStudentsPreviewResponse;
import com.unicare.application.dto.response.ImportStudentsResultResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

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
     * Đọc file Excel (.xlsx) và trả về danh sách xem trước kèm trạng thái hợp lệ/lỗi của từng dòng (không ghi DB).
     */
    ImportStudentsPreviewResponse previewStudentsFromExcel(MultipartFile file);

    /**
     * Import danh sách dòng sinh viên đã được người dùng xem trước và tinh chỉnh (mỗi dòng 1 transaction độc lập).
     */
    ImportStudentsResultResponse importStudentsFromRows(List<ImportStudentRowDto> rows);

    /**
     * Sinh file Excel mẫu (.xlsx) đúng cấu trúc 8 cột phục vụ import sinh viên.
     */
    byte[] generateImportTemplate();
}
