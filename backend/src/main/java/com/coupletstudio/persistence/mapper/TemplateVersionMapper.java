package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.TemplateVersion;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 读取指定底图版本的文件标识、摘要、画布尺寸和排版参数。 */
@Mapper
public interface TemplateVersionMapper {
    @Select("""
            SELECT `id`, `template_id`, `version_no`, `asset_key`, `asset_sha256`, `canvas_width`,
                   `canvas_height`, `layout_version`, `layout_json`, `created_at`
            FROM `template_version`
            WHERE `id` = #{id}
            """)
    Optional<TemplateVersion> findById(@Param("id") Long id);
}
