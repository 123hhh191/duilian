package com.coupletstudio.persistence.entity;

import java.time.LocalDateTime;

/** 一版模型配置的快照。DeepSeek 凭据字段保存环境变量引用。 */
public record ModelConfig(
        Long id,
        String configKey,
        Long versionNo,
        String provider,
        String modelName,
        String endpoint,
        String settingsJson,
        String credentialRef,
        byte[] credentialCiphertext,
        LocalDateTime createdAt
) {
}
