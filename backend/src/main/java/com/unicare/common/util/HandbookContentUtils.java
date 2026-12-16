package com.unicare.common.util;

import com.unicare.application.dto.HandbookSectionDto;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tiện ích chuyển đổi giữa cấu trúc đoạn JSON (sections/blocks) và chuỗi Markdown cho Cẩm nang (UC-12).
 */
public final class HandbookContentUtils {

    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();
    private static final TypeReference<List<HandbookSectionDto>> SECTION_LIST_TYPE = new TypeReference<>() {};
    private static final Pattern MARKDOWN_IMAGE_PATTERN = Pattern.compile("!\\[([^\\]]*)\\]\\(([^)]+)\\)");
    public static final String TYPE_TEXT = "text";
    public static final String TYPE_IMAGE = "image";
    public static final String TYPE_SECTION = "section";

    private HandbookContentUtils() {
    }

    public static List<HandbookSectionDto> normalizeSections(List<HandbookSectionDto> rawSections) {
        if (rawSections == null || rawSections.isEmpty()) {
            return Collections.emptyList();
        }
        List<HandbookSectionDto> normalized = new ArrayList<>();
        for (HandbookSectionDto item : rawSections) {
            if (item == null) {
                continue;
            }
            String text = trimToNull(item.getText());
            String imageUrl = trimToNull(item.getImageUrl());
            String caption = trimToNull(item.getImageCaption());
            if (text == null && imageUrl == null) {
                continue;
            }

            String type = normalizeType(item.getType(), text, imageUrl);
            if (TYPE_IMAGE.equals(type) && imageUrl == null) {
                continue;
            }
            if (TYPE_TEXT.equals(type) && text == null) {
                continue;
            }

            normalized.add(HandbookSectionDto.builder()
                    .type(type)
                    .text(text)
                    .imageUrl(imageUrl)
                    .imageCaption(caption)
                    .build());
        }
        return normalized;
    }

    public static List<HandbookSectionDto> parseMarkdownToSections(String content) {
        String cleanContent = trimToNull(content);
        if (cleanContent == null) {
            return Collections.emptyList();
        }
        List<HandbookSectionDto> sections = new ArrayList<>();
        Matcher matcher = MARKDOWN_IMAGE_PATTERN.matcher(cleanContent);
        int lastIndex = 0;

        while (matcher.find()) {
            String before = trimToNull(cleanContent.substring(lastIndex, matcher.start()));
            if (before != null) {
                sections.add(HandbookSectionDto.builder()
                        .type(TYPE_TEXT)
                        .text(before)
                        .build());
            }
            String caption = trimToNull(matcher.group(1));
            String url = trimToNull(matcher.group(2));
            if (url != null) {
                sections.add(HandbookSectionDto.builder()
                        .type(TYPE_IMAGE)
                        .imageUrl(url)
                        .imageCaption(caption)
                        .build());
            }
            lastIndex = matcher.end();
        }

        String after = trimToNull(cleanContent.substring(lastIndex));
        if (after != null) {
            sections.add(HandbookSectionDto.builder()
                    .type(TYPE_TEXT)
                    .text(after)
                    .build());
        }

        return sections;
    }

    // Đồng bộ chuỗi Markdown từ sections để phục vụ tìm kiếm từ khóa và tương thích ngược
    public static String serializeSectionsToMarkdown(List<HandbookSectionDto> sections) {
        if (sections == null || sections.isEmpty()) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        for (HandbookSectionDto section : sections) {
            if (section == null) {
                continue;
            }
            String text = trimToNull(section.getText());
            String imageUrl = trimToNull(section.getImageUrl());
            String caption = trimToNull(section.getImageCaption());

            if (text != null) {
                parts.add(text);
            }
            if (imageUrl != null) {
                String safeCaption = caption != null
                        ? caption.replace("[", "").replace("]", "")
                        : "Ảnh minh họa";
                parts.add("![" + safeCaption + "](" + imageUrl + ")");
            }
        }
        return String.join("\n\n", parts);
    }

    public static String toJson(List<HandbookSectionDto> sections) {
        if (sections == null || sections.isEmpty()) {
            return null;
        }
        try {
            return JSON_MAPPER.writeValueAsString(sections);
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể tuần tự hóa nội dung cẩm nang sang JSON", ex);
        }
    }

    public static List<HandbookSectionDto> fromJson(String json) {
        String cleanJson = trimToNull(json);
        if (cleanJson == null) {
            return Collections.emptyList();
        }
        try {
            List<HandbookSectionDto> parsed = JSON_MAPPER.readValue(cleanJson, SECTION_LIST_TYPE);
            return parsed != null ? normalizeSections(parsed) : Collections.emptyList();
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    public static String extractFirstImageUrl(List<HandbookSectionDto> sections) {
        if (sections == null || sections.isEmpty()) {
            return null;
        }
        for (HandbookSectionDto section : sections) {
            if (section != null && trimToNull(section.getImageUrl()) != null) {
                return section.getImageUrl().trim();
            }
        }
        return null;
    }

    private static String normalizeType(String rawType, String text, String imageUrl) {
        String cleanType = trimToNull(rawType);
        if (cleanType != null) {
            String lower = cleanType.toLowerCase(Locale.ROOT);
            if (TYPE_TEXT.equals(lower) || TYPE_IMAGE.equals(lower) || TYPE_SECTION.equals(lower)) {
                return lower;
            }
        }
        if (text != null && imageUrl != null) {
            return TYPE_SECTION;
        }
        return imageUrl != null ? TYPE_IMAGE : TYPE_TEXT;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
