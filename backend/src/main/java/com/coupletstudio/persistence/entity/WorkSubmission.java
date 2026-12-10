package com.coupletstudio.persistence.entity;

import java.math.BigInteger;
import java.time.LocalDateTime;

/** 指定作品版本的送审快照，提交号和发布代次供审核结果回写时校验。 */
public record WorkSubmission(
        Long id,
        Long workId,
        Long revisionId,
        BigInteger submissionNo,
        BigInteger publicationGeneration,
        String submissionType,
        String status,
        LocalDateTime createdAt,
        LocalDateTime reviewedAt
) {
}
