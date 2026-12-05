package com.unicare.application.dto.response;

import com.unicare.domain.entity.TransferRecord;
import lombok.*;

import java.time.OffsetDateTime;

/**
 * Thông tin phiếu đề xuất khám chuyên sâu gắn với phiếu tư vấn tâm lý.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransferRecordResponse {

    private Long id;
    private String recordCode;
    private Long checkupId;
    private String targetHospital;
    private String transferReason;
    private String currentCondition;
    private OffsetDateTime transferredAt;

    public static TransferRecordResponse fromEntity(TransferRecord entity) {
        if (entity == null) {
            return null;
        }
        return TransferRecordResponse.builder()
                .id(entity.getId())
                .recordCode(entity.getRecordCode())
                .checkupId(entity.getMedicalCheckup() != null ? entity.getMedicalCheckup().getId() : null)
                .targetHospital(entity.getTargetHospital())
                .transferReason(entity.getTransferReason())
                .currentCondition(entity.getCurrentCondition())
                .transferredAt(entity.getTransferredAt())
                .build();
    }
}
