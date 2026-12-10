package com.coupletstudio.report;

import java.time.LocalDateTime;
import java.util.Optional;
import org.apache.ibatis.annotations.*;

/** 租约到期后用递增尝试号隔离旧 Worker 的迟到结果。 */
@Mapper
public interface ReportReviewQueries {
    @Select("""
            SELECT id, report_id, attempt_count FROM review_task WHERE report_id IS NOT NULL
            AND ((status='PENDING' AND available_at<=#{now}) OR (status='RUNNING' AND lease_until<=#{now}))
            ORDER BY id LIMIT 1 FOR UPDATE SKIP LOCKED
            """)
    Optional<Task> next(LocalDateTime now);

    @Update("""
            UPDATE review_task SET status='RUNNING', attempt_count=attempt_count+1, lease_until=#{lease}
            WHERE id=#{id}
            """)
    void claim(long id, LocalDateTime lease);

    @Select("""
            SELECT r.title, r.upper_line, r.lower_line, r.description, r.theme, c.body
            FROM report p LEFT JOIN work_submission s ON s.id=p.target_submission_id
            LEFT JOIN work_revision r ON r.id=s.revision_id LEFT JOIN comment c ON c.id=p.target_comment_id
            WHERE p.id=#{report}
            """)
    Content content(long report);

    @Update("""
            UPDATE review_task SET status=#{status}, finished_at=#{now}, lease_until=NULL
            WHERE id=#{id} AND attempt_count=#{attempt} AND status='RUNNING'
            """)
    int finish(long id, int attempt, String status, LocalDateTime now);

    @Insert("""
            INSERT INTO review_result (task_id,attempt_no,verdict,service_version,rule_version,detail,evidence_json)
            VALUES (#{id},#{attempt},#{verdict},'deepseek','text-v1',#{detail},#{evidence})
            """)
    void result(long id, int attempt, String verdict, String detail, String evidence);

    record Task(long id, long reportId, int attemptCount) {}
    record Content(String title,String upperLine,String lowerLine,String description,String theme,String body) {}
}
