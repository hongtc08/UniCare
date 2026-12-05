/**
 * DTO nhận dữ liệu Lập Phiếu đề xuất khám chuyên sâu Tâm lý / Tâm thần trên bảng transfer_records (POST /api/medical-records/{id}/transfer).
 */
package com.unicare.application.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

@JsonIgnoreProperties(ignoreUnknown = true)
public class CreateTransferRecordRequest {

    @NotBlank(message = "Cơ sở / Bệnh viện chuyên khoa tiếp nhận không được để trống")
    @Size(max = 150, message = "Tên cơ sở / bệnh viện chuyên khoa không được vượt quá 150 ký tự")
    @JsonAlias({"target_hospital", "benhVienTuyenTren", "hospitalName"})
    private String targetHospital;

    @NotBlank(message = "Lý do đề xuất khám chuyên sâu không được để trống")
    @JsonAlias({"transfer_reason", "lyDoChiTiet", "reason"})
    private String transferReason;

    @NotBlank(message = "Tình trạng tâm lý hiện tại của sinh viên không được để trống")
    @JsonAlias({"current_condition", "tinhTrangHienTai", "condition"})
    private String currentCondition;

    @JsonAlias({"transferred_at", "thoiGianChuyen"})
    private OffsetDateTime transferredAt;

    public CreateTransferRecordRequest() {
    }

    public CreateTransferRecordRequest(
            String targetHospital,
            String transferReason,
            String currentCondition,
            OffsetDateTime transferredAt
    ) {
        this.targetHospital = targetHospital;
        this.transferReason = transferReason;
        this.currentCondition = currentCondition;
        this.transferredAt = transferredAt;
    }

    public String getTargetHospital() {
        return targetHospital;
    }

    public void setTargetHospital(String targetHospital) {
        this.targetHospital = targetHospital;
    }

    public String getTransferReason() {
        return transferReason;
    }

    public void setTransferReason(String transferReason) {
        this.transferReason = transferReason;
    }

    public String getCurrentCondition() {
        return currentCondition;
    }

    public void setCurrentCondition(String currentCondition) {
        this.currentCondition = currentCondition;
    }

    public OffsetDateTime getTransferredAt() {
        return transferredAt;
    }

    public void setTransferredAt(OffsetDateTime transferredAt) {
        this.transferredAt = transferredAt;
    }
}
