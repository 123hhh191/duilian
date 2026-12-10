package com.coupletstudio.governance;

import com.coupletstudio.web.Cursors;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 在同一列表呈现入库前审核与快照复核；入库前缺少目标时保留空值。 */
@Service
public class AdminReviews {
    private final JdbcClient db;
    public AdminReviews(JdbcClient db) { this.db = db; }

    public record Review(String id, String type, String targetId, String status, String verdict,
                         int attemptCount, Instant createdAt, Instant finishedAt) {}
    public record Attempt(int attemptNo,String verdict,String detail,String serviceVersion,String ruleVersion,Instant createdAt) {}
    public record Detail(@com.fasterxml.jackson.annotation.JsonUnwrapped Review review, List<Attempt> attempts) {}

    private static final String SNAPSHOT = """
            SELECT t.id,1 AS source_kind,CASE WHEN t.report_id IS NOT NULL THEN 'REPORT'
                   WHEN t.comment_id IS NOT NULL THEN 'COMMENT' ELSE s.submission_type END AS review_type,
                   COALESCE(t.report_id,t.comment_id,t.submission_id) AS target_id,
                   t.status,rr.verdict,t.attempt_count,t.created_at,t.finished_at
            FROM review_task t LEFT JOIN work_submission s ON s.id=t.submission_id
            LEFT JOIN review_result rr ON rr.task_id=t.id AND rr.attempt_no=t.attempt_count
            """;
    private static final String PREWRITE = """
            SELECT id,0 AS source_kind,CASE scope WHEN 'COMMENT' THEN 'PREWRITE_COMMENT' ELSE scope END AS review_type,work_id AS target_id,
                   CASE WHEN decision='ERROR' THEN 'FAILED' ELSE 'SUCCEEDED' END AS status,
                   CASE decision WHEN 'ALLOW' THEN 'APPROVED' WHEN 'BLOCK' THEN 'REJECTED'
                   WHEN 'REVIEW' THEN 'INCONCLUSIVE' ELSE 'ERROR' END AS verdict,
                   1 AS attempt_count,created_at,created_at AS finished_at FROM text_review_audit
            """;
    private static final RowMapper<Review> ROW = (r,i) -> new Review(
            (r.getInt("source_kind")==0 ? "audit-" : "") + r.getString("id"),
            r.getString("review_type"),r.getString("target_id"),r.getString("status"),r.getString("verdict"),
            r.getInt("attempt_count"),AdminGovernance.time(r,"created_at"),AdminGovernance.time(r,"finished_at"));

    public AdminGovernance.Page<Review> list(String type,String status,Long target,String cursor,Integer limit) {
        AdminGovernance.allowed(type,"DRAFT","PUBLICATION","PREWRITE_COMMENT","INITIAL","EDIT","REPUBLISH","COMMENT","REPORT");
        AdminGovernance.allowed(status,"PENDING","RUNNING","SUCCEEDED","FAILED");
        int size = Cursors.pageSize(limit);
        String scope = AdminGovernance.scope("admin-reviews",type,status,target);
        var params = new ArrayList<Object>();
        String query = "SELECT * FROM (" + SNAPSHOT + " UNION ALL " + PREWRITE + ") ledger WHERE 1=1";
        if (type != null) { query += " AND review_type=?"; params.add(type); }
        if (status != null) { query += " AND status=?"; params.add(status); }
        if (target != null) { query += " AND target_id=?"; params.add(target); }
        if (cursor != null) {
            String[] key = Cursors.decode(scope,cursor).split("\\|",-1);
            if (key.length != 2) throw Cursors.invalid();
            LocalDateTime time;
            try { time = LocalDateTime.parse(key[0]); }
            catch (java.time.DateTimeException invalid) { throw Cursors.invalid(); }
            var id = parse(key[1]);
            int source = id.prewrite() ? 0 : 1;
            query += " AND (created_at < ? OR (created_at=? AND (source_kind < ? OR (source_kind=? AND id < ?))))";
            params.addAll(List.of(time,time,source,source,id.number()));
        }
        params.add(size+1);
        var rows = db.sql(query+" ORDER BY created_at DESC,source_kind DESC,id DESC LIMIT ?").params(params).query(ROW).list();
        if (rows.size() <= size) return new AdminGovernance.Page<>(rows,null);
        var last = rows.get(size-1);
        String next = Cursors.encode(scope,LocalDateTime.ofInstant(last.createdAt(),ZoneOffset.UTC)+"|"+last.id());
        return new AdminGovernance.Page<>(rows.subList(0,size),next);
    }

    private record Id(boolean prewrite,long number) {}
    private static Id parse(String value) {
        boolean prewrite = value.startsWith("audit-");
        return new Id(prewrite,AdminGovernance.positive(prewrite ? value.substring(6) : value));
    }

    @Transactional(readOnly=true)
    public Detail detail(String value) {
        var id = parse(value);
        var review = db.sql((id.prewrite() ? PREWRITE+" WHERE id=?" : SNAPSHOT+" WHERE t.id=?"))
                .param(id.number()).query(ROW).optional().orElseThrow(AdminGovernance::missing);
        List<Attempt> attempts;
        if (id.prewrite()) {
            attempts = db.sql("SELECT category,rule_id,created_at FROM text_review_audit WHERE id=?").param(id.number())
                    .query((r,i) -> new Attempt(1,review.verdict(),r.getString("category"),null,
                            r.getString("rule_id"),AdminGovernance.time(r,"created_at"))).list();
        } else {
            attempts = db.sql("SELECT attempt_no,verdict,detail,service_version,rule_version,created_at FROM review_result WHERE task_id=? ORDER BY attempt_no")
                    .param(id.number()).query((r,i) -> new Attempt(r.getInt("attempt_no"),r.getString("verdict"),
                            r.getString("detail"),r.getString("service_version"),r.getString("rule_version"),
                            AdminGovernance.time(r,"created_at"))).list();
        }
        return new Detail(review,attempts);
    }
}
