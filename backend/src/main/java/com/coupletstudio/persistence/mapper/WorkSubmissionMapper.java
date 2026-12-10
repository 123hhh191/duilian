package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.WorkSubmission;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 读取投稿对应的作品修订、发布轮次和审核状态。 */
@Mapper
public interface WorkSubmissionMapper {
    @Select("""
            SELECT `id`, `work_id`, `revision_id`, `submission_no`, `publication_generation`,
                   `submission_type`, `status`, `created_at`, `reviewed_at`
            FROM `work_submission`
            WHERE `id` = #{id}
            """)
    Optional<WorkSubmission> findById(@Param("id") Long id);
}
