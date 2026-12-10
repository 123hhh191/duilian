package com.coupletstudio.persistence.entity;

import java.time.LocalDateTime;

/** 生肖模板的独立版本，保存素材摘要、画布尺寸和布局参数。 */
public record TemplateVersion(
        Long id,
        Long templateId,
        Long versionNo,
        String assetKey,
        byte[] assetSha256,
        Long canvasWidth,
        Long canvasHeight,
        String layoutVersion,
        String layoutJson,
        LocalDateTime createdAt
) {
}
