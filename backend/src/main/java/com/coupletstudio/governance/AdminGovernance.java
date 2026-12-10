package com.coupletstudio.governance;

import com.coupletstudio.web.ApiException;
import com.coupletstudio.web.Cursors;
import com.coupletstudio.work.PersonalWorks;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 管理员查询和处置。在同一事务中修改业务状态、撤销访问并写入操作记录。 */
@Service
public class AdminGovernance {
    private final JdbcClient db;
    public AdminGovernance(JdbcClient db) { this.db = db; }

    public record Page<T>(List<T> items, String nextCursor) {}
    public record Author(String id, String loginName) {}
    public record Account(String id, String loginName, String role, String status, Instant createdAt) {}
    public record Summary(String reviewId, String status, String verdict, Instant finishedAt) {}
    public record Work(String id, Author author, String draftVersion, String title, String upperLine,
                       String lowerLine, String templateVersionId, PersonalWorks.Publication publication,
                       Summary reviewSummary, Instant updatedAt) {}
    public record Comment(String id, String workId, Author author, String body, String reviewStatus,
                          Summary reviewSummary, Instant deletedAt, Instant createdAt) {}

    private static final String ACCOUNT = "SELECT id,login_name,role,status,created_at FROM account";
    private static final RowMapper<Account> ACCOUNT_ROW = (r, i) -> new Account(r.getString("id"),
            r.getString("login_name"), r.getString("role"), r.getString("status"), time(r,"created_at"));

    static Instant time(ResultSet row, String field) throws SQLException {
        var value = row.getObject(field, java.time.LocalDateTime.class);
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }

    // 每种筛选组合拥有独立的游标，长筛选值摘要化以保持令牌长度稳定。
    static String scope(String name, Object... filters) {
        String serialized = Arrays.stream(filters).map(v -> v == null ? "-" : v.toString().length() + ":" + v)
                .collect(java.util.stream.Collectors.joining("|"));
        return name + ":" + java.util.UUID.nameUUIDFromBytes(serialized.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    static long positive(String value) {
        try {
            long id = Long.parseLong(value);
            if (id > 0) return id;
        } catch (NumberFormatException ignored) { }
        throw Cursors.invalid();
    }

    static String allowed(String value, String... options) {
        if (value != null && !Arrays.asList(options).contains(value))
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "筛选条件无效。");
        return value;
    }

    private <T> Page<T> list(String sql, String idColumn, String scope, List<Object> params,
                             String cursor, Integer limit, RowMapper<T> mapper, Function<T,String> id) {
        int size = Cursors.pageSize(limit);
        if (cursor != null) {
            sql += " AND " + idColumn + " < ?";
            params.add(positive(Cursors.decode(scope, cursor)));
        }
        params.add(size + 1);
        var rows = db.sql(sql + " ORDER BY " + idColumn + " DESC LIMIT ?").params(params).query(mapper).list();
        if (rows.size() <= size) return new Page<>(rows,null);
        return new Page<>(rows.subList(0,size), Cursors.encode(scope,id.apply(rows.get(size-1))));
    }

    private static String filter(List<Object> params, String sql, Object value) {
        if (value == null) return "";
        params.add(value);
        return " AND " + sql;
    }

    public Page<Account> accounts(String loginName, String status, String cursor, Integer limit) {
        var params = new ArrayList<Object>();
        String query = ACCOUNT + " WHERE 1=1" + filter(params, "LOCATE(?,login_name)>0",loginName)
                + filter(params, "status=?", allowed(status, "ACTIVE", "BANNED"));
        return list(query,"id",scope("accounts",loginName,status),params,cursor,limit,ACCOUNT_ROW,Account::id);
    }

    @Transactional
    public Account accountStatus(long actor, long id, boolean ban, String reason) {
        var current = db.sql(ACCOUNT+" WHERE id=? FOR UPDATE").param(id).query(ACCOUNT_ROW).optional()
                .orElseThrow(AdminGovernance::missing);
        if (!"USER".equals(current.role())) throw new ApiException(HttpStatus.CONFLICT,
                "ADMIN_ACCOUNT_PROTECTED","仅可处置普通账号。");
        String status = ban ? "BANNED" : "ACTIVE";
        if (!current.status().equals(status)) {
            db.sql("UPDATE account SET status=? WHERE id=?").params(status,id).update();
            if (ban) db.sql("DELETE FROM SPRING_SESSION WHERE PRINCIPAL_NAME=?").param(current.loginName()).update();
            log(actor,ban ? "BAN_ACCOUNT" : "UNBAN_ACCOUNT","ACCOUNT",id,reason);
        }
        return new Account(current.id(),current.loginName(),current.role(),status,current.createdAt());
    }

    private static final String WORK = """
            SELECT w.id,w.author_id,a.login_name,r.revision_no,r.title,r.upper_line,r.lower_line,r.template_version_id,
                   w.public_submission_id,w.publish_requested,w.publication_restricted,w.updated_at,
                   s.id AS submission_id,s.status AS submission_status,s.reviewed_at,sr.revision_no AS submitted_version,
                   t.id AS review_id,t.status AS task_status,t.finished_at,rr.verdict
            FROM work w JOIN account a ON a.id=w.author_id JOIN work_revision r ON r.id=w.draft_revision_id
            LEFT JOIN work_submission s ON s.id=w.latest_submission_id LEFT JOIN work_revision sr ON sr.id=s.revision_id
            LEFT JOIN review_task t ON t.submission_id=s.id
            LEFT JOIN review_result rr ON rr.task_id=t.id AND rr.attempt_no=t.attempt_count
            """;
    private static Author author(ResultSet r) throws SQLException {
        return new Author(r.getString("author_id"),r.getString("login_name"));
    }
    private static Summary summary(ResultSet r) throws SQLException {
        String id = r.getString("review_id");
        return id == null ? null : new Summary(id,r.getString("task_status"),r.getString("verdict"),time(r,"finished_at"));
    }
    private static final RowMapper<Work> WORK_ROW = (r,i) -> {
        String submission = r.getString("submission_id"), visible = r.getString("public_submission_id");
        var latest = submission == null ? null : new PersonalWorks.SubmissionStatus(submission,
                r.getString("submitted_version"),r.getString("submission_status"),time(r,"reviewed_at"),null);
        var publication = new PersonalWorks.Publication(visible != null,r.getBoolean("publication_restricted"),
                r.getBoolean("publish_requested"),visible,latest);
        return new Work(r.getString("id"),author(r),r.getString("revision_no"),r.getString("title"),
                r.getString("upper_line"),r.getString("lower_line"),r.getString("template_version_id"),publication,
                summary(r),time(r,"updated_at"));
    };

    public Page<Work> works(Long author, Boolean visible, Boolean restricted, String cursor, Integer limit) {
        var params = new ArrayList<Object>();
        String query = WORK + " WHERE 1=1" + filter(params,"w.author_id=?",author)
                + filter(params,"w.is_visible=?",visible) + filter(params,"w.publication_restricted=?",restricted);
        return list(query,"w.id",scope("admin-works",author,visible,restricted),params,cursor,limit,WORK_ROW,Work::id);
    }

    public Work work(long id) {
        return db.sql(WORK+" WHERE w.id=?").param(id).query(WORK_ROW).optional().orElseThrow(AdminGovernance::missing);
    }

    @Transactional
    public Work restrict(long actor, long id, boolean restrict, String reason) {
        boolean current = db.sql("SELECT publication_restricted FROM work WHERE id=? FOR UPDATE")
                .param(id).query(Boolean.class).optional().orElseThrow(AdminGovernance::missing);
        if (current != restrict) {
            if (restrict) {
                db.sql("""
                        UPDATE work SET publication_restricted=TRUE, public_submission_id=NULL, publish_requested=FALSE,
                            published_at=NULL, publication_generation=publication_generation+1, updated_at=CURRENT_TIMESTAMP(6)
                        WHERE id=?
                        """).param(id).update();
            } else {
                // 恢复资格后，当前草稿即使未改动也需要通过新的发布前审核。
                db.sql("UPDATE work_revision SET text_checked_at=NULL WHERE id=(SELECT draft_revision_id FROM work WHERE id=?)")
                        .param(id).update();
                db.sql("UPDATE work SET publication_restricted=FALSE,publication_generation=publication_generation+1,updated_at=CURRENT_TIMESTAMP(6) WHERE id=?")
                        .param(id).update();
            }
            log(actor,restrict ? "TAKE_DOWN_WORK" : "RESTORE_PUBLICATION_ELIGIBILITY","WORK",id,reason);
        }
        return work(id);
    }

    private static final String COMMENT = """
            SELECT c.id,c.work_id,c.author_id,a.login_name,c.body,c.status,c.deleted_at,c.created_at,
                   t.id AS review_id,t.status AS task_status,t.finished_at,rr.verdict
            FROM comment c JOIN account a ON a.id=c.author_id LEFT JOIN review_task t ON t.comment_id=c.id
            LEFT JOIN review_result rr ON rr.task_id=t.id AND rr.attempt_no=t.attempt_count
            """;

    public Page<Comment> comments(Long work, Long author, String status, Boolean deleted, String cursor,Integer limit) {
        var params = new ArrayList<Object>();
        String query = COMMENT + " WHERE 1=1" + filter(params,"c.work_id=?",work) + filter(params,"c.author_id=?",author)
                + filter(params,"c.status=?",allowed(status,"PENDING","APPROVED","REJECTED","FAILED"))
                + filter(params,"(c.deleted_at IS NOT NULL)=?",deleted);
        return list(query,"c.id",scope("admin-comments",work,author,status,deleted),params,cursor,limit,
                (r,i) -> new Comment(r.getString("id"),r.getString("work_id"),author(r),r.getString("body"),
                        r.getString("status"),summary(r),time(r,"deleted_at"),time(r,"created_at")),Comment::id);
    }

    @Transactional
    public void removeComment(long actor,long id,String reason) {
        int changed = db.sql("UPDATE comment SET deleted_at=CURRENT_TIMESTAMP(6) WHERE id=? AND deleted_at IS NULL")
                .param(id).update();
        if (changed > 0) log(actor,"REMOVE_COMMENT","COMMENT",id,reason);
        else if (db.sql("SELECT id FROM comment WHERE id=?").param(id).query(Long.class).optional().isEmpty()) throw missing();
    }

    private void log(long actor,String action,String type,long id,String reason) {
        db.sql("INSERT INTO admin_action_log(operator_id,action_code,target_type,target_id,reason) VALUES(?,?,?,?,?)")
                .params(actor,action,type,id,reason.strip()).update();
    }

    static ApiException missing() {
        return new ApiException(HttpStatus.NOT_FOUND,"RESOURCE_NOT_FOUND","记录不存在。");
    }
}
