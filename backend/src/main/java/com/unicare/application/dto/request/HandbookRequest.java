package com.unicare.application.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class HandbookRequest {

    @NotBlank(message = "Tiêu đề bài viết không được để trống")
    @Size(max = 200, message = "Tiêu đề bài viết không được vượt quá 200 ký tự")
    private String title;

    @NotBlank(message = "Nội dung bài viết không được để trống")
    private String content;

    @NotBlank(message = "Chủ đề bài viết không được để trống")
    @Size(max = 30, message = "Mã chủ đề không được vượt quá 30 ký tự")
    private String topic;

    @Size(max = 10, message = "Trạng thái không được vượt quá 10 ký tự")
    private String status;
}
