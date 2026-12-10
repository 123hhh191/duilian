package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.AdminActionLog;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 按编号读取管理操作的执行人、目标和操作记录。 */
@Mapper
public interface AdminActionLogMapper {
    @Select("""
            SELECT `id`, `operator_id`, `action_code`, `target_type`, `target_id`, `reason`,
                   `detail_json`, `created_at`
            FROM `admin_action_log`
            WHERE `id` = #{id}
            """)
    Optional<AdminActionLog> findById(@Param("id") Long id);
}
