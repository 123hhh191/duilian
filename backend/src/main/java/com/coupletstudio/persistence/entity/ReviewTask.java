package com.coupletstudio.persistence.entity;

import java.time.LocalDateTime;

/** 审核队列记录，每项只关联一种审核目标。领取令牌用于确认写回归属。 */
public record ReviewTask(
        Long id,
        Long submissionId,
        Long commentId,
        Long reportId,
        String serviceVersion,
        String ruleVersion,
        String policySnapshot,
        String status,
        Long attemptCount,
        LocalDateTime availableAt,
        LocalDateTime leaseUntil,
        byte[] claimToken,
        LocalDateTime createdAt,
        LocalDateTime finishedAt
) {
}
