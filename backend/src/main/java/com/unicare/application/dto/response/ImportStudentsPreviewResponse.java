package com.unicare.application.dto.response;

import com.unicare.application.dto.ImportStudentRowDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * DTO phản hồi kết quả xem trước (preview) danh sách sinh viên từ file Excel trước khi import.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ImportStudentsPreviewResponse {

    private int totalRows;
    private int validCount;
    private int errorCount;
    private List<ImportStudentRowDto> rows;
}
