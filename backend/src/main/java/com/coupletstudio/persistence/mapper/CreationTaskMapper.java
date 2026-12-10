package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.CreationTask;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 按任务编号读取创作输入、所用模型版本及执行结果。 */
@Mapper
public interface CreationTaskMapper {
    @Select("""
            SELECT `id`, `account_id`, `model_config_id`, `mode`, `status`, `input_json`, `result_json`,
                   `prompt_version`, `rhyme_data_version`, `rule_version`, `attempt_count`,
                   `available_at`, `lease_until`, `claim_token`, `error_code`, `error_detail`,
                   `created_at`, `finished_at`
            FROM `creation_task`
            WHERE `id` = #{id}
            """)
    Optional<CreationTask> findById(@Param("id") Long id);
}
