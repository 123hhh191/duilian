package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.ZodiacTemplate;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ZodiacTemplateMapper {
    @Select("""
            SELECT `id`, `zodiac_code`, `enabled`, `current_version_id`, `created_at`, `updated_at`
            FROM `zodiac_template`
            WHERE `id` = #{id}
            """)
    Optional<ZodiacTemplate> findById(@Param("id") Long id);
}
