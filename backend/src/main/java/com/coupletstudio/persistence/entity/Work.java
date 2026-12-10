package com.coupletstudio.persistence.entity;

import java.math.BigInteger;
import java.time.LocalDateTime;

/** 作品主记录，分别指向当前个人草稿、最新送审记录和当前公开记录。 */
public record Work(
        Long id,
        Long authorId,
        Long draftRevisionId,
        Long latestSubmissionId,
        Long publicSubmissionId,
        Boolean publishRequested,
        Boolean publicationRestricted,
        BigInteger publicationGeneration,
        LocalDateTime publishedAt,
        Boolean isVisible,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
