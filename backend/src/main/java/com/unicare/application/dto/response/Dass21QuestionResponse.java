package com.unicare.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * DTO mô tả một câu hỏi trong bộ 21 câu hỏi chuẩn DASS-21.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Dass21QuestionResponse {

    private int questionNumber;
    private int index;
    private String content;
    private String subscale;
    private String subscaleLabel;
}
