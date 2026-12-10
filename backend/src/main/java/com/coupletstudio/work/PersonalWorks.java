package com.coupletstudio.work;

import com.coupletstudio.persistence.GeneratedId;
import com.coupletstudio.review.TextReview;
import com.coupletstudio.template.TemplateCatalog;
import com.coupletstudio.web.ApiException;
import com.coupletstudio.web.Cursors;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** 处理作者范围内的草稿读取、保存和版本冲突。 */
@Service
public class PersonalWorks {
    private static final Set<String> STANDARDS = Set.of("PINGSHUI", "ZHONGHUA_NEW");
    private final DraftMapper drafts;
    private final TemplateCatalog templates;
    private final TextReview review;
    private final Publications publications;
    private final TransactionTemplate transactions;

    public PersonalWorks(DraftMapper drafts, TemplateCatalog templates, TextReview review,
                         Publications publications, TransactionTemplate transactions) {
        this.drafts = drafts;
        this.templates = templates;
        this.review = review;
        this.publications = publications;
        this.transactions = transactions;
    }

    public View create(long author, WorkInput input) {
        validate(input);
        var category = review.requirePass(author, null, TextReview.Scope.DRAFT, input.reviewFields());
        return transactions.execute(status -> {
            Long templateVersion = templates.resolveForSave(input.templateVersionId(), null);
            var work = new GeneratedId();
            drafts.createWork(author, work);
            saveRevision(work.getId(), BigInteger.ONE, input, templateVersion, category);
            return get(author, work.getId());
        });
    }

    public View update(long author, long id, WorkInput input) {
        validate(input);
        var before = drafts.findOwned(author, id).orElseThrow(PersonalWorks::missing);
        var generation = before.publicationGeneration();
        Publications.requireVersion(before, input.draftVersion());
        boolean needsReview = before.textCheckedAt() == null || before.tags() == null
                || !before.input().reviewFields().equals(input.reviewFields());
        var category = needsReview ? review.requirePass(author, id, TextReview.Scope.DRAFT, input.reviewFields()) : before.tags();
        return transactions.execute(status -> {
            var locked = publications.lockOwned(author, id);
            if (!before.revisionId().equals(locked.draftRevisionId())) throw versionConflict();
            // 解除限制会清空旧审核标记。此前发起的保存不能把这个标记重新带回草稿。
            if (!generation.equals(locked.publicationGeneration())
                    && drafts.findOwned(author, id).orElseThrow(PersonalWorks::missing).textCheckedAt() == null)
                throw versionConflict();
            Long templateVersion = templates.resolveForSave(input.templateVersionId(), before.templateVersionId());
            BigInteger version = drafts.latestRevisionNumber(id).add(BigInteger.ONE);
            long revision = saveRevision(id, version, input, templateVersion, category);
            publications.exposeEditedRevision(locked, revision, version);
            return get(author, id);
        });
    }

    public void deleteDraft(long author, long id, String version) {
        transactions.executeWithoutResult(status -> {
            var locked = publications.lockOwned(author, id);
            if (locked.draftRevisionId() == null) return;
            var current = drafts.findOwned(author, id).orElseThrow(PersonalWorks::missing);
            Publications.requireVersion(current, version);
            Long published = locked.publicSubmissionId() == null ? null
                    : drafts.publishedRevision(id, locked.publicSubmissionId());
            if (locked.draftRevisionId().equals(published)) throw versionConflict();
            drafts.setRevision(id, published);
        });
    }

    public View get(long author, long id) {
        return drafts.findOwned(author, id).map(View::from).orElseThrow(PersonalWorks::missing);
    }

    public Page list(long author, String cursor, Integer limit, boolean draftsOnly) {
        int count = Cursors.pageSize(limit);
        String scope = (draftsOnly ? "drafts:updated-desc:" : "works:updated-desc:") + author;
        LocalDateTime beforeTime = null;
        Long beforeId = null;
        if (cursor != null) {
            String[] parts = Cursors.decode(scope, cursor).split("\\|", -1);
            if (parts.length != 2) throw Cursors.invalid();
            try {
                beforeTime = LocalDateTime.parse(parts[0]);
                beforeId = Long.valueOf(parts[1]);
            } catch (java.time.DateTimeException | NumberFormatException error) { throw Cursors.invalid(); }
        }
        var rows = drafts.list(author, draftsOnly, beforeTime, beforeId, count + 1);
        String next = null;
        if (rows.size() > count) {
            var boundary = rows.get(count - 1);
            next = Cursors.encode(scope, boundary.updatedAt() + "|" + boundary.id());
        }
        return new Page(rows.stream().limit(count).map(View::from).toList(), next);
    }

    private long saveRevision(long id, BigInteger version, WorkInput input, Long templateVersion, WorkTags category) {
        // 保存时插入新修订并更新草稿指针，旧修订仍可供历史记录引用。
        var revision = new GeneratedId();
        drafts.createRevision(id, version, input, templateVersion, category, revision);
        drafts.setRevision(id, revision.getId());
        return revision.getId();
    }

    private static void validate(WorkInput work) {
        if (!STANDARDS.contains(work.rhymeStandard())) throw invalid("请选择平水韵或中华新韵。");
        if (exceeds(work.title(), 20) || exceeds(work.description(), 300) || exceeds(work.theme(), 255)
                || exceeds(work.upperLine(), 1000) || exceeds(work.lowerLine(), 1000)) {
            throw invalid("作品内容超出允许长度。");
        }
    }

    private static boolean exceeds(String text, int limit) {
        return text != null && text.codePointCount(0, text.length()) > limit;
    }

    private static ApiException invalid(String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", detail);
    }

    static ApiException missing() {
        return new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "作品不存在或不可访问。");
    }

    static ApiException versionConflict() {
        return new ApiException(HttpStatus.CONFLICT, "DRAFT_VERSION_CONFLICT", "作品已更新，请刷新后重试。");
    }

    public record WorkInput(@NotBlank String upperLine, @NotBlank String lowerLine, String title, String description,
                            String theme, @NotBlank String rhymeStandard, String draftVersion, JsonNode templateVersionId) {
        Map<String, String> reviewFields() {
            return Map.of("upperLine", upperLine, "lowerLine", lowerLine, "title", value(title),
                    "description", value(description), "theme", value(theme));
        }

        private static String value(String value) { return value == null ? "" : value; }
    }

    public record View(String id, String upperLine, String lowerLine, String title, String description, String theme,
                       String rhymeStandard, String draftVersion, String templateVersionId, Instant createdAt, Instant updatedAt,
                       Publication publication) {
        static View from(DraftMapper.Row row) {
            var latest = row.latestSubmissionId() == null ? null : new SubmissionStatus(row.latestSubmissionId().toString(),
                    row.submittedRevisionNo().toString(), row.reviewStatus(),
                    row.reviewedAt() == null ? null : row.reviewedAt().toInstant(ZoneOffset.UTC), null);
            String publicId = row.publicSubmissionId() == null ? null : row.publicSubmissionId().toString();
            return new View(row.id().toString(), row.upperLine(), row.lowerLine(), row.title(), row.description(), row.theme(),
                    row.rhymeStandard(), row.revisionNo().toString(),
                    row.templateVersionId() == null ? null : row.templateVersionId().toString(), row.createdAt().toInstant(ZoneOffset.UTC),
                    row.updatedAt().toInstant(ZoneOffset.UTC),
                    new Publication(publicId != null, row.publicationRestricted(), row.publishRequested(), publicId, latest));
        }
    }

    public record SubmissionStatus(String submissionId, String draftVersion, String reviewStatus, Instant reviewedAt, String reason) {}
    public record Publication(boolean visible, boolean publicationRestricted, boolean publishRequested,
                              String publicSubmissionId, SubmissionStatus latestSubmission) {}
    public record Page(List<View> items, String nextCursor) {}
}
