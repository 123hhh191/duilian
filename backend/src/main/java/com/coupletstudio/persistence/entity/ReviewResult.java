package com.coupletstudio.persistence.entity;

import java.time.LocalDateTime;

/** 一次审核尝试的结果，同一任务可以保留多次尝试。 */
public record ReviewResult(
        Long id,
        Long taskId,
        Long attemptNo,
        String verdict,
        String serviceVersion,
        String ruleVersion,
        String evidenceJson,
        String detail,
        LocalDateTime createdAt
) {
}
