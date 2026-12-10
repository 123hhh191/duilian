package com.coupletstudio.work;

import com.coupletstudio.persistence.GeneratedId;
import com.coupletstudio.web.ApiException;
import com.coupletstudio.web.Cursors;
import jakarta.validation.constraints.NotBlank;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 处理作者范围内的草稿读取、保存和版本冲突。 */
@Service
public class PersonalWorks {
    private static final Set<String> STANDARDS = Set.of("PINGSHUI", "ZHONGHUA_NEW");
    private final DraftMapper drafts;

    public PersonalWorks(DraftMapper drafts) { this.drafts = drafts; }

    @Transactional
    public View create(long author, WorkInput input) {
        validate(input);
        var work = new GeneratedId();
        drafts.createWork(author, work);
        saveRevision(work.getId(), BigInteger.ONE, input, null);
        return get(author, work.getId());
    }

    @Transactional
    public View update(long author, long id, WorkInput input) {
        validate(input);
        if (input.draftVersion() == null || !input.draftVersion().matches("[1-9][0-9]{0,19}")) {
            throw invalid("修改作品时需要当前草稿版本号。");
        }
        // 先按作者锁定当前稿，再检查提交的版本号，避免并发保存覆盖较新的修订。
        var current = drafts.lockOwned(author, id).orElseThrow(PersonalWorks::missing);
        if (!current.revisionNo().toString().equals(input.draftVersion())) {
            throw new ApiException(HttpStatus.CONFLICT, "DRAFT_VERSION_CONFLICT", "作品已更新，请刷新后重试。");
        }
        saveRevision(id, current.revisionNo().add(BigInteger.ONE), input, current.templateVersionId());
        return get(author, id);
    }

    public View get(long author, long id) {
        return drafts.findOwned(author, id).map(View::from).orElseThrow(PersonalWorks::missing);
    }

    public Page list(long author, String cursor, Integer limit) {
        int count = Cursors.pageSize(limit);
        String scope = "works:updated-desc:" + author;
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
        var rows = drafts.list(author, beforeTime, beforeId, count + 1);
        String next = null;
        if (rows.size() > count) {
            var boundary = rows.get(count - 1);
            next = Cursors.encode(scope, boundary.updatedAt() + "|" + boundary.id());
        }
        return new Page(rows.stream().limit(count).map(View::from).toList(), next);
    }

    private void saveRevision(long id, BigInteger version, WorkInput input, Long templateVersion) {
        // 保存时插入新修订并更新草稿指针，旧修订仍可供历史记录引用。
        var revision = new GeneratedId();
        drafts.createRevision(id, version, input, templateVersion, revision);
        drafts.setRevision(id, revision.getId());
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

    private static ApiException missing() {
        return new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "作品不存在或不可访问。");
    }

    public record WorkInput(@NotBlank String upperLine, @NotBlank String lowerLine, String title, String description,
                            String theme, @NotBlank String rhymeStandard, String draftVersion) {}

    public record View(String id, String upperLine, String lowerLine, String title, String description, String theme,
                       String rhymeStandard, String draftVersion, Instant createdAt, Instant updatedAt) {
        static View from(DraftMapper.Row row) {
            return new View(row.id().toString(), row.upperLine(), row.lowerLine(), row.title(), row.description(), row.theme(),
                    row.rhymeStandard(), row.revisionNo().toString(), row.createdAt().toInstant(ZoneOffset.UTC),
                    row.updatedAt().toInstant(ZoneOffset.UTC));
        }
    }

    public record Page(List<View> items, String nextCursor) {}
}
