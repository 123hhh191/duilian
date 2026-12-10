package com.coupletstudio.persistence.entity;

import java.math.BigInteger;
import java.time.LocalDateTime;

/** 不可变的作品修订，历史稿与审核快照可继续引用同一修订。 */
public record WorkRevision(
        Long id,
        Long workId,
        BigInteger revisionNo,
        String upperLine,
        String lowerLine,
        String theme,
        String rhymeStandard,
        Long templateVersionId,
        LocalDateTime createdAt,
        String title,
        String description,
        LocalDateTime textCheckedAt
) {
}
