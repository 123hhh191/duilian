package com.coupletstudio.persistence.entity;

import java.time.LocalDateTime;

/** 异步创作任务的持久化记录，保存受理时的版本信息和当前领取租约。 */
public record CreationTask(
        Long id,
        Long accountId,
        Long modelConfigId,
        String mode,
        String status,
        String inputJson,
        String resultJson,
        String promptVersion,
        String rhymeDataVersion,
        String ruleVersion,
        Long attemptCount,
        LocalDateTime availableAt,
        LocalDateTime leaseUntil,
        byte[] claimToken,
        String errorCode,
        String errorDetail,
        LocalDateTime createdAt,
        LocalDateTime finishedAt
) {
}
