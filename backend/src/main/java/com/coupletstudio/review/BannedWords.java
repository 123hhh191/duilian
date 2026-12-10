package com.coupletstudio.review;

import com.coupletstudio.persistence.GeneratedId;
import com.coupletstudio.persistence.entity.BannedWord;
import com.coupletstudio.persistence.mapper.BannedWordMapper;
import com.coupletstudio.web.ApiException;
import com.coupletstudio.web.Cursors;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 管理用于文本审核的字面匹配规则，数据库唯一约束负责并发判重。 */
@Service
public class BannedWords {
    private final BannedWordMapper words;

    public BannedWords(BannedWordMapper words) { this.words = words; }

    public Page list(String keyword, Boolean enabled, String cursor, Integer limit) {
        int size = Cursors.pageSize(limit);
        String filter = keyword == null || keyword.isBlank() ? null : normalized(keyword);
        // 游标包含筛选条件的固定长度指纹，长关键词也能稳定翻页。
        String scope = "admin-words:" + enabled + ":" + (filter == null ? "-" :
                UUID.nameUUIDFromBytes(filter.getBytes(StandardCharsets.UTF_8)).toString());
        Long before = null;
        if (cursor != null) {
            try { before = Long.parseLong(Cursors.decode(scope, cursor)); }
            catch (NumberFormatException error) { throw Cursors.invalid(); }
            if (before <= 0) throw Cursors.invalid();
        }
        var rows = words.list(before, filter, enabled, size + 1);
        String next = rows.size() > size ? Cursors.encode(scope, rows.get(size - 1).id().toString()) : null;
        return new Page(rows.stream().limit(size).map(Word::from).toList(), next);
    }

    @Transactional
    public Word create(ObjectNode input) {
        Change change = change(input, true);
        var key = new GeneratedId();
        try {
            words.insert(change.word(), change.normalized(), change.enabled() == null || change.enabled(), key);
        } catch (DuplicateKeyException error) { throw duplicate(); }
        return get(key.getId());
    }

    @Transactional
    public Word patch(long id, ObjectNode input) {
        Change change = change(input, false);
        try {
            words.patch(id, change.word(), change.normalized(), change.enabled());
        } catch (DuplicateKeyException error) { throw duplicate(); }
        return get(id);
    }

    public void delete(long id) {
        if (words.delete(id) == 0) throw missing();
    }

    private Word get(long id) {
        return words.findById(id).map(Word::from).orElseThrow(BannedWords::missing);
    }

    private static Change change(ObjectNode input, boolean create) {
        if (input == null || input.isEmpty() || (create && !input.has("word"))
                || input.size() != (input.has("word") ? 1 : 0) + (input.has("enabled") ? 1 : 0)) {
            throw invalid("请填写词条或启用状态。");
        }
        if (input.has("word") && !input.get("word").isTextual()) throw invalid("词条必须是文本。");
        if (input.has("enabled") && !input.get("enabled").isBoolean()) throw invalid("启用状态必须是布尔值。");
        String word = input.has("word") ? input.get("word").textValue().strip() : null;
        return new Change(word, word == null ? null : normalized(word),
                input.has("enabled") ? input.get("enabled").booleanValue() : null);
    }

    private static String normalized(String word) {
        String result = TextReview.normalize(word).strip();
        if (result.isBlank() || word.codePointCount(0, word.length()) > 255
                || result.codePointCount(0, result.length()) > 255) {
            throw invalid("词条不能为空，标准化前后均不得超过 255 个字符。");
        }
        return result;
    }

    private static ApiException duplicate() {
        return new ApiException(HttpStatus.CONFLICT, "BANNED_WORD_EXISTS", "标准化后相同的词条已存在。");
    }
    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", message);
    }
    private static ApiException missing() {
        return new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "词条不存在。");
    }

    private record Change(String word, String normalized, Boolean enabled) {}
    public record Page(List<Word> items, String nextCursor) {}
    public record Word(String id, String word, boolean enabled, Instant createdAt, Instant updatedAt) {
        static Word from(BannedWord row) {
            return new Word(row.id().toString(), row.word(), row.enabled(), row.createdAt().toInstant(ZoneOffset.UTC),
                    row.updatedAt().toInstant(ZoneOffset.UTC));
        }
    }
}
