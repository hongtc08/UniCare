package com.unicare.application.dto.response;

import com.unicare.application.dto.HandbookSectionDto;
import com.unicare.common.util.HandbookContentUtils;
import com.unicare.domain.entity.Handbook;
import com.unicare.domain.entity.ManagementStaff;
import com.unicare.domain.entity.User;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HandbookResponse {

    private Long id;
    private String title;
    private String content;
    private String coverImageUrl;
    private List<HandbookSectionDto> sections;
    private String topic;
    private String status;
    private OffsetDateTime publishedAt;
    private Long publisherId;
    private String publisherName;
    private Long authorId;
    private String authorName;
    private String rejectReason;

    public List<HandbookSectionDto> getBlocks() {
        return sections;
    }

    public Long getReviewedById() {
        return publisherId;
    }

    public String getReviewedByName() {
        return publisherName;
    }

    public OffsetDateTime getReviewedAt() {
        return publishedAt;
    }

    public static HandbookResponse fromEntity(Handbook handbook) {
        if (handbook == null) {
            return null;
        }
        ManagementStaff publisher = handbook.getPublisher();
        User publisherUser = publisher != null ? publisher.getUser() : null;
        User author = handbook.getAuthor();

        List<HandbookSectionDto> parsedSections = HandbookContentUtils.fromJson(handbook.getContentBlocks());
        if (parsedSections.isEmpty()) {
            parsedSections = HandbookContentUtils.parseMarkdownToSections(handbook.getContent());
        }

        String effectiveCoverUrl = handbook.getCoverImageUrl();
        if (effectiveCoverUrl == null || effectiveCoverUrl.isBlank()) {
            String firstImage = HandbookContentUtils.extractFirstImageUrl(parsedSections);
            if (firstImage != null && firstImage.length() <= 500) {
                effectiveCoverUrl = firstImage;
            }
        }

        return HandbookResponse.builder()
                .id(handbook.getId())
                .title(handbook.getTitle())
                .content(handbook.getContent())
                .coverImageUrl(effectiveCoverUrl)
                .sections(parsedSections)
                .topic(handbook.getTopic())
                .status(handbook.getStatus())
                .publishedAt(handbook.getPublishedAt())
                .publisherId(publisher != null ? publisher.getId() : null)
                .publisherName(publisherUser != null ? publisherUser.getFullName() : null)
                .authorId(author != null ? author.getId() : null)
                .authorName(author != null ? author.getFullName() : null)
                .rejectReason(handbook.getRejectReason())
                .build();
    }
}
