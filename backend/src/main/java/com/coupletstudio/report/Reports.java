package com.coupletstudio.report;

import com.coupletstudio.persistence.GeneratedId;
import com.coupletstudio.web.ApiException;
import com.coupletstudio.web.Cursors;
import com.coupletstudio.work.PublicationMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 提交举报时记录目标快照，并管理举报查询及结案流程。 */
@Service
public class Reports {
    private final ReportQueries reports;
    private final PublicationMapper publications;
    private final ObjectMapper json;

    public Reports(ReportQueries reports, PublicationMapper publications, ObjectMapper json) {
        this.reports = reports;
        this.publications = publications;
        this.json = json;
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Submission create(long actor, Input input) {
        if (input.targetType()==null || input.reason()==null) throw invalid();
        Long submission = null;
        Long comment = null;
        JsonNode snapshot;
        if (input.targetType()==Type.WORK) {
            if (!positive(input.workId()) || !positive(input.publicSubmissionId()) || input.commentId()!=null) throw invalid();
            var state = publications.lockVisible(input.workId()).orElseThrow(Reports::missing);
            if (!input.publicSubmissionId().equals(state.publicSubmissionId()))
                throw new ApiException(HttpStatus.CONFLICT,"PUBLIC_VERSION_CHANGED","公开版本已更新，请刷新后重试。");
            submission = state.publicSubmissionId();
            snapshot = json.valueToTree(Map.of("workId",input.workId().toString(),"publicSubmissionId",submission.toString()));
        } else {
            if (!positive(input.commentId()) || input.workId()!=null || input.publicSubmissionId()!=null) throw invalid();
            comment = input.commentId();
            long work = reports.commentWork(comment).orElseThrow(Reports::missing);
            var state = publications.lockVisible(work).orElseThrow(Reports::missing);
            reports.lockComment(comment,work,state.publicationGeneration()).orElseThrow(Reports::missing);
            snapshot = json.valueToTree(Map.of("workId",Long.toString(work),"commentId",comment.toString(),
                                                "publicSubmissionId",state.publicSubmissionId().toString()));
        }
        var existing = reports.existing(actor,submission,comment);
        if (existing.isPresent()) {
            var record = existing.get();
            return new Submission(false, new Receipt(record.id().toString(), record.status()));
        }
        var key = new GeneratedId();
        reports.insert(actor,submission,comment,snapshot.toString(),input.reason().name(),key);
        reports.enqueue(key.getId());
        return new Submission(true,new Receipt(key.getId().toString(),Status.PENDING_REVIEW.name()));
    }

    public View detail(long id) { return view(reports.read(id).orElseThrow(Reports::missing)); }

    public Page list(Status status, Type type, String cursor, Integer limit) {
        String scope = "admin:reports:" + status + ":" + type;
        Long before = null;
        if (cursor != null) {
            try { before = Long.valueOf(Cursors.decode(scope,cursor)); }
            catch (NumberFormatException e) { throw Cursors.invalid(); }
            if (before <= 0) throw Cursors.invalid();
        }
        int size = Cursors.pageSize(limit);
        var rows = reports.list(status,type,before,size+1);
        String next = rows.size()>size ? Cursors.encode(scope,rows.get(size-1).id().toString()) : null;
        return new Page(rows.stream().limit(size).map(this::view).toList(),next);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View close(long admin, long id, Close input) {
        if (input.resolution()==null || input.reason()==null || input.reason().isBlank()
                || input.reason().strip().codePoints().count()>200) throw invalid();
        var report = detail(id);
        // 先锁定被举报对象，再锁举报，与举报提交按相同顺序取锁。
        var snapshot = report.targetSnapshot();
        var work = publications.lockVisible(snapshot.path("workId").asLong());
        boolean visible = work.isPresent() && (report.targetType()==Type.WORK
                ? work.get().publicSubmissionId()==snapshot.path("publicSubmissionId").asLong()
                : reports.lockComment(snapshot.path("commentId").asLong(),work.get().id(),
                        work.get().publicationGeneration()).isPresent());
        String status = reports.lockReport(id).orElseThrow(Reports::missing);
        if (status.equals("CLOSED") && input.resolution().name().equals(detail(id).resolution())) return detail(id);
        if (status.equals("CLOSED") || status.equals("PENDING_REVIEW"))
            throw new ApiException(HttpStatus.CONFLICT,"REPORT_STATE_CONFLICT","举报当前状态无法执行此操作。");
        if (input.resolution()!=Resolution.NO_VIOLATION && visible)
            throw new ApiException(HttpStatus.CONFLICT,"REPORT_TARGET_VISIBLE","该举报对象仍然公开，请先核实处置结果。");
        reports.update(id,"CLOSED",input.resolution().name(),admin,LocalDateTime.now(ZoneOffset.UTC));
        reports.logClose(admin,id,input.reason().strip());
        return detail(id);
    }

    private View view(ReportQueries.Row row) {
        try {
            var snapshot = json.readTree(row.targetSnapshot());
            var type = row.targetCommentId()==null ? Type.WORK : Type.COMMENT;
            var summary = row.taskId()==null ? null : new Summary(row.taskId().toString(),row.taskStatus(),row.verdict(),
                    instant(row.finishedAt()));
            return new View(row.id().toString(),type,snapshot.path(type==Type.WORK?"workId":"commentId").asText(),
                    snapshot,row.reporterId().toString(),row.reason(),row.status(),row.resolution(),summary,
                    instant(row.createdAt()),instant(row.closedAt()));
        } catch (JsonProcessingException e) { throw new IllegalStateException("举报快照无法读取",e); }
    }

    private static Instant instant(LocalDateTime value) { return value==null ? null : value.toInstant(ZoneOffset.UTC); }
    private static boolean positive(Long id) { return id!=null && id>0; }
    private static ApiException invalid() { return new ApiException(HttpStatus.BAD_REQUEST,"INVALID_REQUEST","请检查举报对象、原因或结案参数。"); }
    private static ApiException missing() { return new ApiException(HttpStatus.NOT_FOUND,"RESOURCE_NOT_FOUND","举报或公开对象不存在。"); }

    public enum Type { WORK, COMMENT }
    public enum Reason { ABUSE, SEXUAL, VIOLENCE, ILLEGAL, FRAUD, SPAM, OTHER }
    public enum Resolution { NO_VIOLATION, ACTION_TAKEN, TARGET_UNAVAILABLE }
    public enum Status { PENDING_REVIEW, PENDING_MANUAL, PENDING_ACTION, CLOSED }
    public record Input(Type targetType, Long workId, Long publicSubmissionId, Long commentId, Reason reason) {}
    public record Close(Resolution resolution, String reason) {}
    public record Receipt(String reportId,String status) {}
    public record Submission(boolean created, Receipt receipt) {}
    public record Summary(String reviewId,String status,String verdict,Instant finishedAt) {}
    public record View(String id,Type targetType,String targetId,JsonNode targetSnapshot,String reporterId,String reason,
                       String status,String resolution,Summary reviewSummary,Instant createdAt,Instant closedAt) {}
    public record Page(List<View> items,String nextCursor) {}
}
