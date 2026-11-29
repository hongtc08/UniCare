package com.unicare.application.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * DTO đại diện cho một câu trả lời đơn lẻ theo số thứ tự câu hỏi (1..21) và điểm (0..3).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class Dass21AnswerItemRequest {

    @JsonAlias({"questionId", "id", "index", "question_number"})
    private Integer questionNumber;

    @JsonAlias({"value", "point", "answer"})
    private Integer score;
}
