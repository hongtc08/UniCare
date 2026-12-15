package com.unicare.application.dto.response;

import com.unicare.domain.entity.Dass21AiAnalysis;
import lombok.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * DTO phản hồi kết quả phân tích AI cho bài đánh giá tâm lý DASS-21 (Contract A & A+).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Dass21AiAnalysisResponse {

    public static final String AI_DISCLAIMER =
            "Chỉ mang tính sàng lọc tham khảo, không thay thế chẩn đoán y khoa.";

    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    private Long id;
    private String overview;
    private String emotionalTrend;
    private String selfCareAdvice;
    private String recommendationLevel;
    private Boolean isFallback;
    private OffsetDateTime analyzedAt;
    @Builder.Default
    private String disclaimer = AI_DISCLAIMER;
    private List<String> expertBrief;
    private List<String> riskFlags;
    private List<String> suggestedQuestions;

    /**
     * Mặc định ẩn các trường chuyên môn của Chuyên gia để tránh lộ ra giao diện Sinh viên.
     */
    public static Dass21AiAnalysisResponse fromEntity(Dass21AiAnalysis entity) {
        return fromEntity(entity, false);
    }

    public static Dass21AiAnalysisResponse fromEntity(Dass21AiAnalysis entity, boolean includeExpertView) {
        if (entity == null) {
            return null;
        }
        Dass21AiAnalysisResponseBuilder builder = Dass21AiAnalysisResponse.builder()
                .id(entity.getId())
                .overview(entity.getOverview())
                .emotionalTrend(entity.getEmotionalTrend())
                .selfCareAdvice(entity.getSelfCareAdvice())
                .recommendationLevel(entity.getRecommendationLevel())
                .isFallback(Boolean.TRUE.equals(entity.getIsFallback()))
                .analyzedAt(entity.getAnalyzedAt())
                .disclaimer(AI_DISCLAIMER);

        if (includeExpertView) {
            builder.expertBrief(parseStringList(entity.getExpertBrief()))
                    .riskFlags(parseStringList(entity.getRiskFlags()))
                    .suggestedQuestions(parseStringList(entity.getSuggestedQuestions()));
        } else {
            builder.expertBrief(null)
                    .riskFlags(null)
                    .suggestedQuestions(null);
        }

        return builder.build();
    }

    public static List<String> parseStringList(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return Collections.emptyList();
        }
        try {
            JsonNode node = JSON_MAPPER.readTree(rawJson.trim());
            if (!node.isArray()) {
                return Collections.emptyList();
            }
            List<String> items = new ArrayList<>();
            for (JsonNode element : node) {
                if (element != null && element.isString()) {
                    String text = element.asString().trim();
                    if (!text.isEmpty()) {
                        items.add(text);
                    }
                }
            }
            return List.copyOf(items);
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    public static String serializeStringList(List<String> items) {
        if (items == null || items.isEmpty()) {
            return "[]";
        }
        List<String> normalized = items.stream()
                .filter(item -> item != null && !item.isBlank())
                .map(String::trim)
                .toList();
        return JSON_MAPPER.writeValueAsString(normalized);
    }
}
