package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.ReviewTask;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 按编号读取审核任务及其关联的审核对象。 */
@Mapper
public interface ReviewTaskMapper {
    @Select("""
            SELECT `id`, `submission_id`, `comment_id`, `report_id`, `service_version`, `rule_version`,
                   `policy_snapshot`, `status`, `attempt_count`, `available_at`, `lease_until`,
                   `claim_token`, `created_at`, `finished_at`
            FROM `review_task`
            WHERE `id` = #{id}
            """)
    Optional<ReviewTask> findById(@Param("id") Long id);
}
