package com.unicare.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * Entity đại diện cho bảng dass21_ai_analyses (Kết quả phân tích AI cho bài test DASS-21, quan hệ 1-1).
 */
@Entity
@Table(name = "dass21_ai_analyses")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Dass21AiAnalysis {

    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dass21_result_id", nullable = false, unique = true)
    private Dass21Result dass21Result;

    @Column(name = "overview", columnDefinition = "TEXT", nullable = false)
    private String overview;

    @Column(name = "emotional_trend", columnDefinition = "TEXT", nullable = false)
    private String emotionalTrend;

    @Column(name = "self_care_advice", columnDefinition = "TEXT", nullable = false)
    private String selfCareAdvice;

    @Column(name = "recommendation_level", nullable = false, length = 20)
    private String recommendationLevel;

    @Column(name = "is_fallback", nullable = false)
    @Builder.Default
    private Boolean isFallback = false;

    @Column(name = "analyzed_at", nullable = false)
    @Builder.Default
    private OffsetDateTime analyzedAt = OffsetDateTime.now(VIETNAM_ZONE);

    @Column(name = "expert_brief", columnDefinition = "TEXT")
    private String expertBrief;

    @Column(name = "risk_flags", columnDefinition = "TEXT")
    private String riskFlags;

    @Column(name = "suggested_questions", columnDefinition = "TEXT")
    private String suggestedQuestions;

    @PrePersist
    public void prePersist() {
        if (this.isFallback == null) {
            this.isFallback = false;
        }
        if (this.analyzedAt == null) {
            this.analyzedAt = OffsetDateTime.now(VIETNAM_ZONE);
        }
    }
}
