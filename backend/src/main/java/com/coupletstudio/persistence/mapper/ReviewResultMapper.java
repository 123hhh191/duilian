package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.ReviewResult;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ReviewResultMapper {
    @Select("""
            SELECT `id`, `task_id`, `attempt_no`, `verdict`, `service_version`, `rule_version`,
                   `evidence_json`, `detail`, `created_at`
            FROM `review_result`
            WHERE `id` = #{id}
            """)
    Optional<ReviewResult> findById(@Param("id") Long id);
}
