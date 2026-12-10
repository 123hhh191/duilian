package com.coupletstudio.persistence.entity;

import java.time.LocalDateTime;

/** 针对公开作品快照或评论的举报。目标内容快照供后续复核。 */
public record Report(
        Long id,
        Long reporterId,
        Long targetSubmissionId,
        Long targetCommentId,
        String targetSnapshot,
        String reason,
        String status,
        String resolution,
        Long closedBy,
        LocalDateTime closedAt,
        LocalDateTime createdAt
) {
}
