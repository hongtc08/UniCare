package com.unicare.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Collections;
import java.util.List;

/**
 * DTO trả về lịch sử các lần làm bài trắc nghiệm DASS-21 của sinh viên.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Dass21HistoryResponse {

    private int totalTests;
    private Dass21ResultResponse latestResult;
    @Builder.Default
    private List<Dass21ScorePointResponse> scoreTrend = Collections.emptyList();
    @Builder.Default
    private List<Dass21ResultResponse> results = Collections.emptyList();
}
