package com.coupletstudio.work;

import com.coupletstudio.persistence.GeneratedId;
import com.coupletstudio.review.TextReview;
import com.coupletstudio.review.AcceptedReviews;
import com.coupletstudio.web.ApiException;
import com.coupletstudio.web.Cursors;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class Square {
    private final SquareMapper square;
    private final PublicationMapper publications;
    private final TextReview review;
    private final AcceptedReviews acceptedReviews;
    private final TransactionTemplate transactions;

    public Square(SquareMapper square, PublicationMapper publications, TextReview review, AcceptedReviews acceptedReviews,
                  TransactionTemplate transactions) {
        this.square = square;
        this.publications = publications;
        this.review = review;
        this.acceptedReviews = acceptedReviews;
        this.transactions = transactions;
    }

    public Page<Work> list(long actor, String cursor, Integer limit) {
        String scope = "square:works";
        var boundary = boundary(scope, cursor);
        int count = Cursors.pageSize(limit);
        var rows = square.list(actor, boundary.time(), boundary.id(), count + 1);
        String next = rows.size() > count ? cursor(scope, rows.get(count - 1).publishedAt(), rows.get(count - 1).id()) : null;
        return new Page<>(rows.stream().limit(count).map(Work::from).toList(), next);
    }

    public Work detail(long actor, long work) {
        return Work.from(square.visible(actor, work).orElseThrow(Square::missing));
    }

    public void requireVersion(long work, long expected) {
        long current = square.visibleVersion(work).orElseThrow(Square::missing);
        if (expected != current) throw changed();
    }

    @Transactional
    public Like setLike(long actor, long work, boolean liked) {
        publications.lockVisible(work).orElseThrow(Square::missing);
        if (liked) square.like(work, actor);
        else square.unlike(work, actor);
        return new Like(liked, square.likes(work));
    }

    public Page<Comment> comments(long work, String cursor, Integer limit) {
        String scope = "square:comments:" + work;
        var boundary = boundary(scope, cursor);
        int count = Cursors.pageSize(limit);
        long before = square.visibleVersion(work).orElseThrow(Square::missing);
        var rows = square.comments(work, boundary.time(), boundary.id(), count + 1);
        requireVersion(work, before);
        String next = rows.size() > count ? cursor(scope, rows.get(count - 1).createdAt(), rows.get(count - 1).id()) : null;
        return new Page<>(rows.stream().limit(count).map(Comment::from).toList(), next);
    }

    public PostedComment addComment(long actor, long work, String input) {
        String body = input.strip();
        if (body.isBlank() || body.codePointCount(0, body.length()) > 500) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "评论长度应为 1 至 500 字。");
        }
        long expected = square.visibleVersion(work).orElseThrow(Square::missing);
        review.requirePass(actor, work, TextReview.Scope.COMMENT, Map.of("body", body));
        return transactions.execute(status -> {
            var locked = publications.lockVisible(work).orElseThrow(Square::missing);
            if (locked.publicSubmissionId() != expected) throw changed();
            var id = new GeneratedId();
            square.comment(work, actor, locked.publicationGeneration(), body, id);
            acceptedReviews.comment(id.getId());
            return new PostedComment(id.getId().toString(), "APPROVED");
        });
    }

    @Transactional
    public void deleteComment(long actor, long comment) {
        if (square.ownsComment(comment, actor) == 0) throw missing();
        square.deleteComment(comment, actor);
    }

    private static Boundary boundary(String scope, String cursor) {
        if (cursor == null) return new Boundary(null, null);
        String[] parts = Cursors.decode(scope, cursor).split("\\|", -1);
        if (parts.length != 2) throw Cursors.invalid();
        try {
            long id = Long.parseLong(parts[1]);
            if (id <= 0) throw Cursors.invalid();
            return new Boundary(LocalDateTime.parse(parts[0]), id);
        } catch (java.time.DateTimeException | NumberFormatException error) {
            throw Cursors.invalid();
        }
    }

    private static String cursor(String scope, LocalDateTime time, long id) {
        return Cursors.encode(scope, time + "|" + id);
    }

    private static String version(Long id) { return id == null ? null : id.toString(); }

    private static ApiException missing() {
        return new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "公开作品或评论不存在。");
    }

    private static ApiException changed() {
        return new ApiException(HttpStatus.CONFLICT, "PUBLIC_VERSION_CHANGED", "公开版本已更新，请刷新后重试。");
    }

    private record Boundary(LocalDateTime time, Long id) {}
    public record Author(String id, String loginName) {}
    public record Page<T>(List<T> items, String nextCursor) {}
    public record Like(boolean likedByMe, long likeCount) {}
    public record PostedComment(String commentId, String reviewStatus) {}
    public record Comment(String id, Author author, String body, Instant createdAt) {
        static Comment from(SquareMapper.CommentRow row) {
            return new Comment(row.id().toString(), new Author(row.authorId().toString(), row.loginName()),
                    row.body(), row.createdAt().toInstant(ZoneOffset.UTC));
        }
    }
    public record Work(String id, Author author, String title, String description, String upperLine, String lowerLine,
                       String theme, String rhymeStandard, String templateVersionId, String publicSubmissionId,
                       Instant publishedAt, long likeCount, boolean likedByMe, long commentCount) {
        static Work from(SquareMapper.WorkRow row) {
            return new Work(row.id().toString(), new Author(row.authorId().toString(), row.loginName()), row.title(),
                    row.description(), row.upperLine(), row.lowerLine(), row.theme(), row.rhymeStandard(),
                    version(row.templateVersionId()), row.publicSubmissionId().toString(),
                    row.publishedAt().toInstant(ZoneOffset.UTC), row.likeCount(), row.likedByMe(), row.commentCount());
        }
    }
}
