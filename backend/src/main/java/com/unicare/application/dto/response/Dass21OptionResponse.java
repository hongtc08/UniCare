package com.unicare.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * DTO mô tả một lựa chọn điểm (0-3) cho bộ câu hỏi DASS-21.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Dass21OptionResponse {

    private int score;
    private String label;
}
