package com.coupletstudio.report;

import com.coupletstudio.review.TextReview;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** 复核已公开过的固定版本。模型调用发生在事务外，结论和举报状态在同一事务写入。 */
@Component
@ConditionalOnProperty(name="couplet.report.worker.enabled", matchIfMissing=true)
public class ReportReviewWorker {
    private static final Logger LOG = LoggerFactory.getLogger(ReportReviewWorker.class);
    private final ReportReviewQueries queue;
    private final ReportQueries reports;
    private final TextReview review;
    private final TransactionTemplate transactions;
    private final ObjectMapper json;

    public ReportReviewWorker(ReportReviewQueries queue, ReportQueries reports, TextReview review,
                              TransactionTemplate transactions, ObjectMapper json) {
        this.queue = queue;
        this.reports = reports;
        this.review = review;
        this.transactions = transactions;
        this.json = json;
    }

    @Scheduled(fixedDelayString="${couplet.report.poll-delay-ms:2000}")
    public void runOne() {
        var task = transactions.execute(ignored -> {
            var now = LocalDateTime.now(ZoneOffset.UTC);
            var ready = queue.next(now);
            if (ready.isEmpty()) return null;
            var selected = ready.get();
            if (selected.attemptCount()>0) {
                queue.result(selected.id(),selected.attemptCount(),"ERROR","LEASE_EXPIRED",null);
            }
            queue.claim(selected.id(),now.plusMinutes(3));
            return selected;
        });
        if (task==null) return;
        var verdict = inspect(task.reportId());
        var route = route(verdict.decision());
        String evidence = verdict.ruleId()==null ? null : json.createObjectNode()
                .put("ruleId",verdict.ruleId().toString()).put("normalizedWord",verdict.normalizedWord()).toString();
        transactions.executeWithoutResult(ignored -> {
            var now = LocalDateTime.now(ZoneOffset.UTC);
            int attempt = task.attemptCount()+1;
            if (queue.finish(task.id(),attempt,route.taskStatus(),now)==0) return;
            queue.result(task.id(),attempt,route.verdict(),verdict.category(),evidence);
            if (reports.lockReport(task.reportId()).filter("PENDING_REVIEW"::equals).isPresent()) {
                reports.update(task.reportId(),route.status(),route.resolution(),null,route.resolution()==null ? null : now);
            }
        });
    }

    private TextReview.Verdict inspect(long reportId) {
        try {
            var content = queue.content(reportId);
            if (content == null) return new TextReview.Verdict("ERROR", "TARGET_UNAVAILABLE");
            return review.inspect(TextReview.Scope.REPORT, fields(content));
        } catch (RuntimeException failure) {
            // 异常消息可能包含数据库参数或模型文本，日志仅保留可排查的任务和异常类型。
            LOG.warn("Report {} review failed ({})", reportId, failure.getClass().getSimpleName());
            return new TextReview.Verdict("ERROR", "SERVICE_ERROR");
        }
    }

    static Map<String,String> fields(ReportReviewQueries.Content content) {
        if (content.body()!=null) return Map.of("body",content.body());
        return Map.of("upperLine",content.upperLine(),"lowerLine",content.lowerLine(),
                "title",Objects.toString(content.title(),""),"description",Objects.toString(content.description(),""),
                "theme",Objects.toString(content.theme(),""));
    }

    static Route route(String decision) {
        return switch (decision) {
            case "ALLOW" -> new Route("SUCCEEDED","APPROVED","CLOSED","NO_VIOLATION");
            case "BLOCK" -> new Route("SUCCEEDED","REJECTED","PENDING_ACTION",null);
            case "REVIEW" -> new Route("SUCCEEDED","INCONCLUSIVE","PENDING_MANUAL",null);
            default -> new Route("FAILED","ERROR","PENDING_MANUAL",null);
        };
    }

    record Route(String taskStatus,String verdict,String status,String resolution) {}
}
