package com.unicare.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Collections;
import java.util.List;

/**
 * DTO trả về bộ câu hỏi chuẩn DASS-21 gồm hướng dẫn, 4 lựa chọn điểm (0-3) và 21 câu hỏi.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Dass21QuestionnaireResponse {

    private String code;
    private String title;
    private String instruction;
    private String disclaimer;
    private int totalQuestions;
    private int minScorePerQuestion;
    private int maxScorePerQuestion;
    private int scoreMultiplier;
    @Builder.Default
    private List<Dass21OptionResponse> options = Collections.emptyList();
    @Builder.Default
    private List<Dass21QuestionResponse> questions = Collections.emptyList();
}
