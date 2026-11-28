package com.unicare.domain.enums;

import java.util.Arrays;
import java.util.Optional;

/**
 * Enum định nghĩa 5 mức độ đánh giá theo thang đo tâm lý DASS-21 và gợi ý hành động tương ứng.
 */
public enum Dass21Severity {
    NORMAL(0, "Bình thường", "GREEN", "Tiếp tục duy trì lối sống lành mạnh", "/mental-health", null),
    MILD(1, "Nhẹ", "BLUE", "Xem bài hướng dẫn thư giãn trong Cẩm nang", "/health-knowledge", null),
    MODERATE(2, "Vừa", "YELLOW", "Cân nhắc đặt lịch tư vấn tâm lý", "/lich-kham", "TU_VAN_TAM_LY"),
    SEVERE(3, "Nặng", "ORANGE", "Đăng ký lịch tư vấn tâm lý ngay", "/lich-kham", "TU_VAN_TAM_LY"),
    EXTREMELY_SEVERE(4, "Rất nặng", "RED", "Đăng ký lịch tư vấn tâm lý ngay", "/lich-kham", "TU_VAN_TAM_LY");

    private final int rank;
    private final String label;
    private final String alertColor;
    private final String actionLabel;
    private final String actionPath;
    private final String recommendedServiceType;

    Dass21Severity(
            int rank,
            String label,
            String alertColor,
            String actionLabel,
            String actionPath,
            String recommendedServiceType
    ) {
        this.rank = rank;
        this.label = label;
        this.alertColor = alertColor;
        this.actionLabel = actionLabel;
        this.actionPath = actionPath;
        this.recommendedServiceType = recommendedServiceType;
    }

    public int getRank() {
        return rank;
    }

    public String getLabel() {
        return label;
    }

    public String getAlertColor() {
        return alertColor;
    }

    public boolean isCounselingUrgent() {
        return this == SEVERE || this == EXTREMELY_SEVERE;
    }

    public String getActionLabel() {
        return actionLabel;
    }

    public String getActionPath() {
        return actionPath;
    }

    public String getRecommendedServiceType() {
        return recommendedServiceType;
    }

    public static Optional<Dass21Severity> fromLabelOrCode(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        return Arrays.stream(values())
                .filter(s -> s.name().equalsIgnoreCase(trimmed) || s.label.equalsIgnoreCase(trimmed))
                .findFirst();
    }

    public static Dass21Severity maxOf(Dass21Severity... severities) {
        if (severities == null || severities.length == 0) {
            return NORMAL;
        }
        Dass21Severity highest = NORMAL;
        for (Dass21Severity severity : severities) {
            if (severity != null && severity.rank > highest.rank) {
                highest = severity;
            }
        }
        return highest;
    }
}
