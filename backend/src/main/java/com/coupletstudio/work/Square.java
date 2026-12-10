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

/** 读取公开作品和个人互动信息，并处理关注、点赞及评论。 */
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

    public enum ConnectionType { FOLLOWING, FOLLOWERS }
    public record Person(String id, String loginName, String nickname, String avatarUrl) {}

    public Page<Person> connections(long actor, ConnectionType type, String query, Long after, Integer limit) {
        int count = Cursors.pageSize(limit);
        var rows = square.connections(actor, type == ConnectionType.FOLLOWERS, query.strip(), after, count + 1);
        var items = rows.stream().limit(count)
                .map(row -> new Person(Long.toString(row.id()), row.loginName(), row.nickname(), row.avatarUrl())).toList();
        return new Page<>(items, rows.size() > count ? items.getLast().id() : null);
    }

    public record ProfileStats(long following, long followers, long receivedLikes) {}

    public ProfileStats profileStats(long actor) {
        return square.profileStats(actor);
    }

    public record AuthorIdentity(String id, String loginName, String nickname, String avatarUrl,
                                 boolean followedByMe, boolean followsMe) {}
    public record AuthorProfile(AuthorIdentity author, ProfileStats stats) {}

    @Transactional(readOnly = true)
    public AuthorProfile authorProfile(long actor, long author) {
        var identity = square.publicAuthor(actor, author).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "用户主页不可用。"));
        return new AuthorProfile(identity, profileStats(author));
    }

    public Page<Work> authorWorks(long actor, long author, String cursor, Integer limit) {
        var scope = "author:works:" + author;
        var start = boundary(scope, cursor);
        int count = Cursors.pageSize(limit);
        var rows = square.authorWorks(actor, author, start.time(), start.id(), count + 1);
        String next = null;
        if (rows.size() > count) {
            var last = rows.get(count - 1);
            next = cursor(scope, last.publishedAt(), last.id());
        }
        return new Page<>(rows.stream().limit(count).map(Work::from).toList(), next);
    }

    public enum Feed { ALL, PUBLISHED, LIKED }

    public enum Order { TOP, LATEST, LIKES, COMMENTS }

    /** 将搜索词和筛选条件绑定到游标范围，防止沿用其他查询的排序位置。 */
    public Page<Work> list(long actor, String cursor, Integer limit, Feed feed, WorkCategory category,
                           WorkTags.Meaning meaning, WorkTags.Form form, WorkTags.Animal animal, Order order, String query) {
        String term = query.strip();
        String scope = String.join(":", "gallery", feed.name(), feed == Feed.ALL ? "" : Long.toString(actor),
                order.name(), String.valueOf(category), String.valueOf(meaning), String.valueOf(form), String.valueOf(animal));
        if (!term.isEmpty()) scope += ":q:" + java.util.UUID.nameUUIDFromBytes(term.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        LocalDateTime before = null;
        Long beforeId = null;
        long score = 0;
        if (cursor != null) {
            var parts = Cursors.decode(scope, cursor).split("[|]", -1);
            if (parts.length != 3) throw Cursors.invalid();
            try {
                score = Long.parseLong(parts[0]);
                before = LocalDateTime.parse(parts[1]);
                beforeId = Long.parseLong(parts[2]);
                if (score < 0 || beforeId <= 0) throw Cursors.invalid();
            } catch (java.time.DateTimeException | NumberFormatException invalid) { throw Cursors.invalid(); }
        }
        int count = Cursors.pageSize(limit);
        var rows = square.list(actor, feed == Feed.PUBLISHED, feed == Feed.LIKED, category, meaning, form, animal,
                animal == null ? null : animal.templateCode, term, order, score, before, beforeId, count + 1);
        String next = null;
        if (rows.size() > count) {
            var last = rows.get(count - 1);
            long lastScore = switch (order) {
                case LIKES -> last.likeCount();
                case COMMENTS -> last.commentCount();
                case TOP -> last.likeCount() + 2 * last.commentCount();
                case LATEST -> 0;
            };
            next = Cursors.encode(scope, lastScore + "|" + last.publishedAt() + "|" + last.id());
        }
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
    public record Follow(boolean followedByMe) {}

    @Transactional
    public Follow setFollow(long actor, long author, boolean followed) {
        if (actor == author) throw new ApiException(HttpStatus.BAD_REQUEST, "SELF_FOLLOW_NOT_ALLOWED", "无法关注自己。");
        square.lockAuthor(author).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "作者不可用。"));
        if (followed) square.follow(actor, author);
        else square.unfollow(actor, author);
        return new Follow(followed);
    }

    public record Like(boolean likedByMe, long likeCount) {}
    public record PostedComment(String commentId, String reviewStatus) {}
    public record Comment(String id, Author author, String body, Instant createdAt) {
        static Comment from(SquareMapper.CommentRow row) {
            return new Comment(row.id().toString(), new Author(row.authorId().toString(), row.loginName()),
                    row.body(), row.createdAt().toInstant(ZoneOffset.UTC));
        }
    }
    public record WorkAuthor(String id, String loginName, String nickname, String avatarUrl, boolean followedByMe) {}
    public record Work(String id, WorkAuthor author, String title, String description, String upperLine, String lowerLine,
                       WorkCategory squareCategory, String theme, String rhymeStandard, String templateVersionId, String publicSubmissionId,
                       Instant publishedAt, long likeCount, boolean likedByMe, long commentCount) {
        static Work from(SquareMapper.WorkRow row) {
            return new Work(row.id().toString(), new WorkAuthor(row.authorId().toString(), row.loginName(), row.nickname(), row.avatarUrl(), row.followedByMe()), row.title(),
                    row.description(), row.upperLine(), row.lowerLine(), row.squareCategory(), row.theme(), row.rhymeStandard(),
                    version(row.templateVersionId()), row.publicSubmissionId().toString(),
                    row.publishedAt().toInstant(ZoneOffset.UTC), row.likeCount(), row.likedByMe(), row.commentCount());
        }
    }
}
