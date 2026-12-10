package com.coupletstudio.review;

import com.coupletstudio.persistence.GeneratedId;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;

/** 为已经允许写入的公开提交和评论关联决策依据。复用不触发模型调用。 */
@Mapper
public interface AcceptedReviews {
    @Insert("""
            INSERT INTO review_task(submission_id,comment_id,service_version,rule_version,policy_snapshot,
                                    status,attempt_count,finished_at)
            VALUES(#{submission},#{comment},#{source},'text-v1','{"pipeline":"keyword_then_deepseek"}',
                   'SUCCEEDED',1,CURRENT_TIMESTAMP(6))
            """)
    @Options(useGeneratedKeys=true,keyProperty="key.id",keyColumn="id")
    void insert(@Param("submission") Long submission,@Param("comment") Long comment,
                @Param("source") String source,@Param("key") GeneratedId key);

    @Insert("""
            INSERT INTO review_result(task_id,attempt_no,verdict,service_version,rule_version,detail)
            VALUES(#{task},1,'APPROVED',#{source},'text-v1',#{detail})
            """)
    void result(@Param("task") long task,@Param("source") String source,@Param("detail") String detail);

    default void submission(long id) {
        var key = new GeneratedId();
        insert(id,null,"REUSED_PREWRITE",key);
        result(key.getId(),"REUSED_PREWRITE","本提交采用该修订已通过的入库前审核结果。");
    }

    default void comment(long id) {
        var key = new GeneratedId();
        insert(null,id,"PREWRITE_DECISION",key);
        result(key.getId(),"PREWRITE_DECISION","关联本次评论写入前已通过的关键词和模型审核结果。");
    }
}
