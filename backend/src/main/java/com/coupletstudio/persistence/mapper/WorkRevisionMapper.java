package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.WorkRevision;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 读取指定修订的联文快照，适合需要读取历史版本的调用方。 */
@Mapper
public interface WorkRevisionMapper {
    @Select("""
            SELECT `id`, `work_id`, `revision_no`, `upper_line`, `lower_line`, `theme`, `rhyme_standard`,
                   `template_version_id`, `created_at`, `title`, `description`, `text_checked_at`
            FROM `work_revision`
            WHERE `id` = #{id}
            """)
    Optional<WorkRevision> findById(@Param("id") Long id);
}
