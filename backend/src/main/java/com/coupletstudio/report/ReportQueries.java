package com.coupletstudio.report;

import com.coupletstudio.persistence.GeneratedId;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.*;

/** 举报只持久化公开对象的标识，复核时以不可变的提交或评论定位原文。 */
@Mapper
public interface ReportQueries {
    @Select("SELECT work_id FROM comment WHERE id=#{comment}")
    Optional<Long> commentWork(long comment);

    @Select("""
            SELECT id FROM comment WHERE id=#{comment} AND work_id=#{work} AND publication_generation=#{generation}
            AND status='APPROVED' AND deleted_at IS NULL FOR UPDATE
            """)
    Optional<Long> lockComment(long comment, long work, java.math.BigInteger generation);

    @Select("""
            SELECT id, status FROM report WHERE reporter_id=#{actor} AND
            (target_submission_id=#{submission} OR target_comment_id=#{comment}) FOR UPDATE
            """)
    Optional<Receipt> existing(long actor, Long submission, Long comment);

    @Insert("""
            INSERT INTO report (reporter_id, target_submission_id, target_comment_id, target_snapshot, reason)
            VALUES (#{actor}, #{submission}, #{comment}, #{snapshot}, #{reason})
            """)
    @Options(useGeneratedKeys=true, keyProperty="key.id", keyColumn="id")
    void insert(long actor, Long submission, Long comment, String snapshot, String reason, GeneratedId key);

    @Insert("""
            INSERT INTO review_task (report_id, service_version, rule_version, policy_snapshot)
            VALUES (#{report}, 'deepseek', 'text-v1', '{"pipeline":"keyword_then_deepseek"}')
            """)
    void enqueue(long report);

    String ROW = """
            SELECT p.id, p.reporter_id, p.target_snapshot, p.target_submission_id, p.target_comment_id,
                   p.reason, p.status, p.resolution, p.created_at, p.closed_at,
                   t.id AS task_id, t.status AS task_status, t.finished_at, r.verdict
            FROM report p LEFT JOIN review_task t ON t.report_id=p.id
            LEFT JOIN review_result r ON r.task_id=t.id AND r.attempt_no=t.attempt_count
            """;

    @Select(ROW + " WHERE p.id=#{report}")
    Optional<Row> read(long report);

    @Select({"<script>", ROW, " WHERE 1=1",
            "<if test='status != null'>AND p.status=#{status}</if>",
            "<if test='type != null and type.name() == \"WORK\"'>AND p.target_submission_id IS NOT NULL</if>",
            "<if test='type != null and type.name() == \"COMMENT\"'>AND p.target_comment_id IS NOT NULL</if>",
            "<if test='before != null'>AND p.id &lt; #{before}</if>",
            "ORDER BY p.id DESC LIMIT #{limit}", "</script>"})
    List<Row> list(Reports.Status status, Reports.Type type, Long before, int limit);

    @Select("SELECT status FROM report WHERE id=#{report} FOR UPDATE")
    Optional<String> lockReport(long report);

    @Update("""
            UPDATE report SET status=#{status}, resolution=#{resolution}, closed_by=#{admin}, closed_at=#{closedAt}
            WHERE id=#{report}
            """)
    void update(long report, String status, String resolution, Long admin, LocalDateTime closedAt);

    @Insert("""
            INSERT INTO admin_action_log(operator_id, action_code, target_type, target_id, reason)
            VALUES (#{admin}, 'CLOSE_REPORT','REPORT',#{report},#{reason})
            """)
    void logClose(long admin,long report,String reason);

    record Receipt(Long id,String status) {}
    record Row(Long id, Long reporterId, String targetSnapshot, Long targetSubmissionId, Long targetCommentId,
               String reason, String status, String resolution, LocalDateTime createdAt, LocalDateTime closedAt,
               Long taskId, String taskStatus, LocalDateTime finishedAt, String verdict) {}
}
