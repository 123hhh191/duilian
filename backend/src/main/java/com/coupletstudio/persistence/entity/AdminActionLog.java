package com.coupletstudio.persistence.entity;

import java.time.LocalDateTime;

/** 管理操作审计记录，保存操作人、目标、原因和当时的必要上下文。 */
public record AdminActionLog(
        Long id,
        Long operatorId,
        String actionCode,
        String targetType,
        Long targetId,
        String reason,
        String detailJson,
        LocalDateTime createdAt
) {
}
