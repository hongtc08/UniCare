package com.unicare.application.dto.response;

import com.unicare.domain.entity.Dass21AiAnalysis;
import lombok.*;

import java.time.OffsetDateTime;

/**
 * DTO phản hồi kết quả phân tích AI cho bài đánh giá tâm lý DASS-21 (Contract A).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Dass21AiAnalysisResponse {

    public static final String AI_DISCLAIMER =
            "Chỉ mang tính sàng lọc tham khảo, không thay thế chẩn đoán y khoa.";

    private Long id;
    private String overview;
    private String emotionalTrend;
    private String selfCareAdvice;
    private String recommendationLevel;
    private Boolean isFallback;
    private OffsetDateTime analyzedAt;
    @Builder.Default
    private String disclaimer = AI_DISCLAIMER;

    public static Dass21AiAnalysisResponse fromEntity(Dass21AiAnalysis entity) {
        if (entity == null) {
            return null;
        }
        return Dass21AiAnalysisResponse.builder()
                .id(entity.getId())
                .overview(entity.getOverview())
                .emotionalTrend(entity.getEmotionalTrend())
                .selfCareAdvice(entity.getSelfCareAdvice())
                .recommendationLevel(entity.getRecommendationLevel())
                .isFallback(Boolean.TRUE.equals(entity.getIsFallback()))
                .analyzedAt(entity.getAnalyzedAt())
                .disclaimer(AI_DISCLAIMER)
                .build();
    }
}
