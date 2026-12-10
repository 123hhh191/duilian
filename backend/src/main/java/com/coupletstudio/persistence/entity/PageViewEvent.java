package com.coupletstudio.persistence.entity;

import java.time.LocalDateTime;

/** 单次浏览事件，客户端事件 ID 用于去重。 */
public record PageViewEvent(
        byte[] eventId,
        String pageKey,
        Long accountId,
        LocalDateTime createdAt
) {
}
