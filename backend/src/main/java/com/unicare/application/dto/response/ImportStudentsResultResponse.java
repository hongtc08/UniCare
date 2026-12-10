package com.unicare.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO kết quả Import danh sách sinh viên từ file Excel (UC-10.B).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ImportStudentsResultResponse {

    private int totalRows;
    private int successCount;
    private int errorCount;

    @Builder.Default
    private List<RowError> errors = new ArrayList<>();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RowError {
        private int rowNumber;
        private String studentCode;
        private String reason;
    }
}
