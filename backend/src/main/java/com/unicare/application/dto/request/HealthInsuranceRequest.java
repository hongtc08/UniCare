package com.unicare.application.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@JsonIgnoreProperties(ignoreUnknown = true)
public class HealthInsuranceRequest {

    @NotBlank(message = "Mã thẻ BHYT không được để trống")
    @Size(min = 10, max = 15, message = "Mã thẻ BHYT phải có độ dài từ 10 đến 15 ký tự")
    @Pattern(
            regexp = "^(?i)(?:\\d{10}|\\d{12}|[A-Z]{2}\\d{13})$",
            message = "Mã thẻ BHYT không đúng định dạng chuẩn Việt Nam (gồm 10 chữ số, 12 chữ số định danh cá nhân/CCCD hoặc 15 ký tự: 2 chữ cái đầu và 13 chữ số)"
    )
    private String cardNumber;

    @NotNull(message = "Mã ID sinh viên (studentId) không được để trống")
    private Long studentId;

    @NotNull(message = "Ngày bắt đầu hiệu lực không được để trống")
    private LocalDate effectiveDate;

    @NotNull(message = "Ngày hết hạn không được để trống")
    private LocalDate expirationDate;

    @NotBlank(message = "Nơi đăng ký khám chữa bệnh ban đầu không được để trống")
    @Size(max = 150, message = "Nơi đăng ký khám chữa bệnh ban đầu không được vượt quá 150 ký tự")
    private String initialHospital;

    @Size(max = 150, message = "Nơi cấp/đổi thẻ BHYT không được vượt quá 150 ký tự")
    private String issueAt;

    @Size(max = 500, message = "Đường dẫn ảnh thẻ BHYT không được vượt quá 500 ký tự")
    @JsonAlias("card_image_url")
    private String cardImageUrl;

    public HealthInsuranceRequest() {
    }

    public HealthInsuranceRequest(
            String cardNumber,
            Long studentId,
            LocalDate effectiveDate,
            LocalDate expirationDate,
            String initialHospital
    ) {
        this.cardNumber = cardNumber;
        this.studentId = studentId;
        this.effectiveDate = effectiveDate;
        this.expirationDate = expirationDate;
        this.initialHospital = initialHospital;
    }

    public HealthInsuranceRequest(
            String cardNumber,
            Long studentId,
            LocalDate effectiveDate,
            LocalDate expirationDate,
            String initialHospital,
            String issueAt
    ) {
        this.cardNumber = cardNumber;
        this.studentId = studentId;
        this.effectiveDate = effectiveDate;
        this.expirationDate = expirationDate;
        this.initialHospital = initialHospital;
        this.issueAt = issueAt;
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public void setCardNumber(String cardNumber) {
        this.cardNumber = cardNumber;
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public LocalDate getEffectiveDate() {
        return effectiveDate;
    }

    public void setEffectiveDate(LocalDate effectiveDate) {
        this.effectiveDate = effectiveDate;
    }

    public LocalDate getExpirationDate() {
        return expirationDate;
    }

    public void setExpirationDate(LocalDate expirationDate) {
        this.expirationDate = expirationDate;
    }

    public String getInitialHospital() {
        return initialHospital;
    }

    public void setInitialHospital(String initialHospital) {
        this.initialHospital = initialHospital;
    }

    public String getIssueAt() {
        return issueAt;
    }

    public void setIssueAt(String issueAt) {
        this.issueAt = issueAt;
    }

    public String getCardImageUrl() {
        return cardImageUrl;
    }

    public void setCardImageUrl(String cardImageUrl) {
        this.cardImageUrl = cardImageUrl;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String cardNumber;
        private Long studentId;
        private LocalDate effectiveDate;
        private LocalDate expirationDate;
        private String initialHospital;
        private String issueAt;
        private String cardImageUrl;

        public Builder cardNumber(String cardNumber) {
            this.cardNumber = cardNumber;
            return this;
        }

        public Builder studentId(Long studentId) {
            this.studentId = studentId;
            return this;
        }

        public Builder effectiveDate(LocalDate effectiveDate) {
            this.effectiveDate = effectiveDate;
            return this;
        }

        public Builder expirationDate(LocalDate expirationDate) {
            this.expirationDate = expirationDate;
            return this;
        }

        public Builder initialHospital(String initialHospital) {
            this.initialHospital = initialHospital;
            return this;
        }

        public Builder issueAt(String issueAt) {
            this.issueAt = issueAt;
            return this;
        }

        public Builder cardImageUrl(String cardImageUrl) {
            this.cardImageUrl = cardImageUrl;
            return this;
        }

        public HealthInsuranceRequest build() {
            HealthInsuranceRequest request = new HealthInsuranceRequest(
                    cardNumber, studentId, effectiveDate, expirationDate, initialHospital, issueAt);
            request.setCardImageUrl(cardImageUrl);
            return request;
        }
    }
}
