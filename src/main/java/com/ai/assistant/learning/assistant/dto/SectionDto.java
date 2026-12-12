package com.ai.assistant.learning.assistant.dto;

import com.ai.assistant.learning.assistant.topic.Section;

public record SectionDto(String heading, int level, String contentMd, int order) {
    public static SectionDto from(Section s) {
        return new SectionDto(s.getHeading(), s.getHeadingLevel(), s.getContentMd(), s.getSortOrder());
    }
}
