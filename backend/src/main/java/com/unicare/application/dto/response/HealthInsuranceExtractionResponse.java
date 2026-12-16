package com.unicare.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * DTO phản hồi kết quả trích xuất thông tin thẻ BHYT từ hình ảnh bằng AI (UC-03 fallback).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HealthInsuranceExtractionResponse {

    private String cardNumber;
    private LocalDate effectiveDate;
    private LocalDate expirationDate;
    private String initialHospital;
    private String issueAt;
}
