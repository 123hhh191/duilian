package com.coupletstudio.persistence.entity;

import java.time.LocalDateTime;

/** 唯一活动模型配置的指针。切换指针后，仅新建任务使用该版本。 */
public record ActiveModel(
        Byte id,
        Long modelConfigId,
        LocalDateTime updatedAt
) {
}
