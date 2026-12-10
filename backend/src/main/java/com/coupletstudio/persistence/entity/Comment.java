package com.coupletstudio.persistence.entity;

import java.math.BigInteger;
import java.time.LocalDateTime;

/** 作品评论记录，保留提交时的发布代次，审核和删除状态共同决定可见性。 */
public record Comment(
        Long id,
        Long workId,
        Long authorId,
        BigInteger publicationGeneration,
        String body,
        String status,
        LocalDateTime createdAt,
        LocalDateTime reviewedAt,
        LocalDateTime deletedAt
) {
}
