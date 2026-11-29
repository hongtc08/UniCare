package com.unicare.application.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * DTO nhận bài làm trắc nghiệm tâm lý DASS-21 từ Sinh viên.
 * Hỗ trợ mảng 21 câu trả lời điểm 0-3 (answers) hoặc danh sách cặp câu hỏi - điểm (responses).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class SubmitDass21Request {

    @JsonAlias({"cauTraLoi", "scores", "values"})
    private List<Integer> answers;

    @JsonAlias({"items", "questionAnswers"})
    private List<Dass21AnswerItemRequest> responses;

    @JsonAlias({"test_date", "submittedAt"})
    private OffsetDateTime testDate;
}
