package com.unicare.application.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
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
@JsonInclude(JsonInclude.Include.NON_NULL)
public class HandbookSectionDto {

    private String type;

    private String text;

    @JsonAlias({"url", "image_url"})
    private String imageUrl;

    @JsonAlias({"caption", "image_caption"})
    private String imageCaption;

    public String getUrl() {
        return imageUrl;
    }

    public String getCaption() {
        return imageCaption;
    }
}
