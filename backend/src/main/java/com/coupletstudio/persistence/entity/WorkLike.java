package com.coupletstudio.persistence.entity;

import java.time.LocalDateTime;

/** 用户与作品的点赞关系，以作品和账号组成的复合键保证唯一性。 */
public record WorkLike(
        Long workId,
        Long accountId,
        LocalDateTime createdAt
) {
}
