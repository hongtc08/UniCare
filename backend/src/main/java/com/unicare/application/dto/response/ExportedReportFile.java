package com.unicare.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * DTO chứa nội dung nhị phân, tên tệp và MIME type của báo cáo đã xuất
 */
@Getter
@Builder
@AllArgsConstructor
public class ExportedReportFile {

    private final byte[] content;
    private final String filename;
    private final String contentType;
}
