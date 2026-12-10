package com.coupletstudio.persistence.entity;

import java.time.LocalDateTime;

/** 账号持久化记录，包含密码哈希。对外的会话响应使用 AccountView。 */
public record Account(
        Long id,
        String loginName,
        String passwordHash,
        String role,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
