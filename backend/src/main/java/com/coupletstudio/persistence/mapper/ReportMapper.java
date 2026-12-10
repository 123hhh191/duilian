package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.Report;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 按编号读取举报目标、处理状态和结案信息。 */
@Mapper
public interface ReportMapper {
    @Select("""
            SELECT `id`, `reporter_id`, `target_submission_id`, `target_comment_id`, `target_snapshot`,
                   `reason`, `status`, `resolution`, `closed_by`, `closed_at`, `created_at`
            FROM `report`
            WHERE `id` = #{id}
            """)
    Optional<Report> findById(@Param("id") Long id);
}
