package com.coupletstudio.persistence.entity;

/** Spring Session JDBC 管理的会话头，其中创建、访问和到期时间以毫秒时间戳存储。 */
public record SpringSession(
        String primaryId,
        String sessionId,
        Long creationTime,
        Long lastAccessTime,
        Integer maxInactiveInterval,
        Long expiryTime,
        String principalName
) {
}
