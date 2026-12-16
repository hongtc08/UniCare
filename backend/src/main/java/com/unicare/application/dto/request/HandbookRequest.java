package com.unicare.application.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.unicare.application.dto.HandbookSectionDto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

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

    private String content;

    @Size(max = 500, message = "Đường dẫn ảnh bìa không được vượt quá 500 ký tự")
    @JsonAlias("cover_image_url")
    private String coverImageUrl;

    @JsonAlias({"blocks", "contentBlocks", "content_blocks"})
    private List<HandbookSectionDto> sections;

    @NotBlank(message = "Chủ đề bài viết không được để trống")
    @Size(max = 30, message = "Mã chủ đề không được vượt quá 30 ký tự")
    private String topic;

    @Size(max = 10, message = "Trạng thái không được vượt quá 10 ký tự")
    private String status;
}
