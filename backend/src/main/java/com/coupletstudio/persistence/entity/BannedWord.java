package com.coupletstudio.persistence.entity;

import java.time.LocalDateTime;

/** 审核词库记录，原词用于展示，归一化词用于匹配和判重。 */
public record BannedWord(
        Long id,
        String word,
        String normalizedWord,
        Boolean enabled,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
