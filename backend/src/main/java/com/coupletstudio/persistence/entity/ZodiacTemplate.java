package com.coupletstudio.persistence.entity;

import java.time.LocalDateTime;

/** 按生肖区分的模板槽位，指向当前模板版本。 */
public record ZodiacTemplate(
        Long id,
        String zodiacCode,
        Boolean enabled,
        Long currentVersionId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
