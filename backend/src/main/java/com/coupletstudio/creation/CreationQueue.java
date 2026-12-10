package com.coupletstudio.creation;

import com.coupletstudio.persistence.GeneratedId;
import java.time.LocalDateTime;
import java.util.Optional;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 通过领取令牌更新异步创作任务，防止超时工作线程覆盖后续处理结果。 */
@Mapper
public interface CreationQueue {
    @Insert("""
            INSERT INTO creation_task(account_id, model_config_id, mode, input_json,
                                      prompt_version, rhyme_data_version, rule_version)
            VALUES (#{account}, #{config}, #{mode}, #{input}, #{prompt}, #{rhyme}, #{rule})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "key.id", keyColumn = "id")
    void enqueue(@Param("account") long account, @Param("config") long config, @Param("mode") String mode, @Param("input") String input,
                 @Param("prompt") String prompt, @Param("rhyme") String rhyme, @Param("rule") String rule,
                 @Param("key") GeneratedId key);

    // 跳过其他工作线程正锁定的记录，并允许重新领取租约已过期的任务。
    @Select("""
            SELECT id, model_config_id, input_json, attempt_count FROM creation_task
            WHERE attempt_count < 3 AND
                ((status = 'PENDING' AND available_at <= CURRENT_TIMESTAMP(6))
                 OR (status = 'RUNNING' AND lease_until <= CURRENT_TIMESTAMP(6)))
            ORDER BY available_at, id LIMIT 1 FOR UPDATE SKIP LOCKED
            """)
    Optional<Pending> lockNext();

    @Update("""
            UPDATE creation_task SET status = 'RUNNING', attempt_count = attempt_count + 1,
                claim_token = #{token}, lease_until = #{lease}, error_code = NULL, error_detail = NULL
            WHERE id = #{id}
            """)
    void claim(@Param("id") long id, @Param("token") byte[] token, @Param("lease") LocalDateTime lease);

    @Update("""
            UPDATE creation_task SET status = 'FAILED', error_code = 'MODEL_UNAVAILABLE',
                error_detail = '创作任务执行超时。', finished_at = CURRENT_TIMESTAMP(6),
                claim_token = NULL, lease_until = NULL
            WHERE status = 'RUNNING' AND attempt_count >= 3 AND lease_until <= CURRENT_TIMESTAMP(6)
            """)
    void failExpired();

    // 重试更新原任务。三个写回操作都校验领取令牌，旧工作线程的令牌被替换后便不能覆盖结果。
    @Update("""
            UPDATE creation_task SET status = 'PENDING', available_at = #{available}, claim_token = NULL, lease_until = NULL
            WHERE id = #{id} AND claim_token = #{token} AND status = 'RUNNING'
            """)
    void requeue(@Param("id") long id, @Param("token") byte[] token, @Param("available") LocalDateTime available);

    @Update("""
            UPDATE creation_task SET status = 'SUCCEEDED', result_json = #{result}, finished_at = CURRENT_TIMESTAMP(6),
                claim_token = NULL, lease_until = NULL
            WHERE id = #{id} AND claim_token = #{token} AND status = 'RUNNING'
            """)
    void succeed(@Param("id") long id, @Param("token") byte[] token, @Param("result") String result);

    @Update("""
            UPDATE creation_task SET status = 'FAILED', error_code = #{code}, error_detail = #{detail},
                finished_at = CURRENT_TIMESTAMP(6), claim_token = NULL, lease_until = NULL
            WHERE id = #{id} AND claim_token = #{token} AND status = 'RUNNING'
            """)
    void fail(@Param("id") long id, @Param("token") byte[] token, @Param("code") String code, @Param("detail") String detail);

    record Pending(Long id, Long modelConfigId, String inputJson, Long attemptCount) {}
}
