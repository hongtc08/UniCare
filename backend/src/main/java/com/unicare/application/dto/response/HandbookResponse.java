package com.unicare.application.dto.response;

import com.unicare.domain.entity.Handbook;
import com.unicare.domain.entity.ManagementStaff;
import com.unicare.domain.entity.User;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HandbookResponse {

    private Long id;
    private String title;
    private String content;
    private String topic;
    private String status;
    private OffsetDateTime publishedAt;
    private Long publisherId;
    private String publisherName;

    public static HandbookResponse fromEntity(Handbook handbook) {
        if (handbook == null) {
            return null;
        }
        ManagementStaff publisher = handbook.getPublisher();
        User publisherUser = publisher != null ? publisher.getUser() : null;
        return HandbookResponse.builder()
                .id(handbook.getId())
                .title(handbook.getTitle())
                .content(handbook.getContent())
                .topic(handbook.getTopic())
                .status(handbook.getStatus())
                .publishedAt(handbook.getPublishedAt())
                .publisherId(publisher != null ? publisher.getId() : null)
                .publisherName(publisherUser != null ? publisherUser.getFullName() : null)
                .build();
    }
}
