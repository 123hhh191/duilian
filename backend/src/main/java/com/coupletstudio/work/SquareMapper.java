package com.coupletstudio.work;

import com.coupletstudio.persistence.GeneratedId;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 将作品关联到当前公开投稿和修订，按筛选条件、排序分值及游标读取广场卡片。 */
@Mapper
public interface SquareMapper {
    @Select("""
            SELECT (SELECT COUNT(*) FROM account_follow WHERE follower_id = #{actor}) AS following,
                   (SELECT COUNT(*) FROM account_follow WHERE followed_id = #{actor}) AS followers,
                   (SELECT COUNT(*) FROM work w JOIN work_like l ON l.work_id = w.id
                    WHERE w.author_id = #{actor} AND w.is_visible = TRUE) AS received_likes
            """)
    Square.ProfileStats profileStats(@Param("actor") long actor);

    @Select("""
            SELECT a.id, a.login_name, COALESCE(NULLIF(a.nickname,''),a.login_name) AS nickname, a.avatar_url,
              EXISTS(SELECT 1 FROM account_follow WHERE follower_id=#{actor} AND followed_id=a.id) AS followed_by_me,
              EXISTS(SELECT 1 FROM account_follow WHERE follower_id=a.id AND followed_id=#{actor}) AS follows_me
            FROM account a WHERE a.id=#{author} AND a.role='USER' AND a.status='ACTIVE'
            """)
    Optional<Square.AuthorIdentity> publicAuthor(@Param("actor") long actor, @Param("author") long author);

    record PersonRow(long id, String loginName, String nickname, String avatarUrl) {}

    @Select({"<script>", "SELECT a.id, a.login_name, COALESCE(NULLIF(a.nickname,''), a.login_name) AS nickname, a.avatar_url",
            "FROM account_follow f JOIN account a ON",
            "<choose><when test='followers'>a.id=f.follower_id WHERE f.followed_id=#{actor}</when>",
            "<otherwise>a.id=f.followed_id WHERE f.follower_id=#{actor}</otherwise></choose>",
            "<if test='after != null'> AND a.id &lt; #{after}</if>",
            "<if test='query != null and query != &quot;&quot;'> AND (LOCATE(LOWER(#{query}), LOWER(a.login_name)) &gt; 0",
            "OR LOCATE(LOWER(#{query}), LOWER(a.nickname)) &gt; 0)</if>",
            "ORDER BY a.id DESC LIMIT #{limit}", "</script>"})
    List<PersonRow> connections(@Param("actor") long actor, @Param("followers") boolean followers,
                                @Param("query") String query, @Param("after") Long after, @Param("limit") int limit);

    String VISIBLE = """
            FROM work w
            JOIN work_submission s ON s.id = w.public_submission_id AND s.work_id = w.id AND s.status = 'APPROVED'
            JOIN work_revision r ON r.id = s.revision_id AND r.work_id = w.id
            JOIN account a ON a.id = w.author_id
            WHERE w.is_visible = TRUE
            """;
    String COMMENT_VISIBLE = "c.status = 'APPROVED' AND c.deleted_at IS NULL "
            + "AND c.publication_generation = w.publication_generation ";
    String CARD = """
            SELECT w.id, w.author_id, a.login_name, COALESCE(NULLIF(a.nickname, ''), a.login_name) AS nickname, a.avatar_url, r.title, r.description, r.upper_line, r.lower_line,
                   r.square_category, r.theme, r.rhyme_standard, r.template_version_id, w.public_submission_id, w.published_at,
                   EXISTS (SELECT 1 FROM account_follow f WHERE f.follower_id = #{actor} AND f.followed_id = w.author_id) AS followed_by_me,
                   (SELECT COUNT(*) FROM work_like l WHERE l.work_id = w.id) AS like_count,
                   EXISTS (SELECT 1 FROM work_like l WHERE l.work_id = w.id AND l.account_id = #{actor}) AS liked_by_me,
                   (SELECT COUNT(*) FROM comment c WHERE c.work_id = w.id AND
            """ + COMMENT_VISIBLE + ") AS comment_count ";

    @Select({"<script>SELECT ranked.* FROM (SELECT cards.*,",
            "<choose><when test='order.name() == &quot;LIKES&quot;'>like_count</when>",
            "<when test='order.name() == &quot;COMMENTS&quot;'>comment_count</when>",
            "<when test='order.name() == &quot;TOP&quot;'>like_count + 2 * comment_count</when>",
            "<otherwise>0</otherwise></choose> AS ranking FROM (", CARD, VISIBLE,
            "<if test='term != &quot;&quot;'> AND (LOCATE(LOWER(#{term}), LOWER(r.title)) &gt; 0",
            "OR LOCATE(LOWER(#{term}), LOWER(r.upper_line)) &gt; 0 OR LOCATE(LOWER(#{term}), LOWER(r.lower_line)) &gt; 0",
            "OR LOCATE(LOWER(#{term}), LOWER(r.theme)) &gt; 0 OR LOCATE(LOWER(#{term}), LOWER(a.nickname)) &gt; 0",
            "OR LOCATE(LOWER(#{term}), LOWER(a.login_name)) &gt; 0)</if>",
            "<if test='meaning != null'> AND r.square_meaning=#{meaning}</if>",
            "<if test='form != null'> AND r.square_form=#{form}</if>",
            "<if test='animal != null'> AND (r.square_animal=#{animal} OR EXISTS (SELECT 1 FROM template_version tv",
            "JOIN zodiac_template z ON z.id=tv.template_id WHERE tv.id=r.template_version_id AND z.zodiac_code=#{templateCode}))</if>",
            "<if test='category != null'> AND r.square_category = #{category}</if>",
            "<if test='published'> AND w.author_id = #{actor}</if>",
            "<if test='liked'> AND EXISTS (SELECT 1 FROM work_like l WHERE l.work_id = w.id AND l.account_id = #{actor})</if>",
            ") cards) ranked WHERE 1=1",
            "<if test='before != null'> AND (ranking &lt; #{score} OR (ranking=#{score} AND (published_at &lt; #{before}",
            "OR (published_at=#{before} AND id &lt; #{beforeId}))))</if>",
            "ORDER BY ranking DESC, published_at DESC, id DESC LIMIT #{limit}", "</script>"})
    List<WorkRow> list(@Param("actor") long actor, @Param("published") boolean published, @Param("liked") boolean liked,
                       @Param("category") WorkCategory category, @Param("meaning") WorkTags.Meaning meaning,
                       @Param("form") WorkTags.Form form, @Param("animal") WorkTags.Animal animal,
                       @Param("templateCode") String templateCode, @Param("term") String term, @Param("order") Square.Order order,
                       @Param("score") long score, @Param("before") LocalDateTime before,
                       @Param("beforeId") Long beforeId, @Param("limit") int limit);

    @Select({"<script>", CARD, VISIBLE, "AND w.author_id=#{author} AND a.role='USER' AND a.status='ACTIVE'",
            "<if test='before != null'>AND (w.published_at &lt; #{before} OR",
            "(w.published_at=#{before} AND w.id &lt; #{beforeId}))</if>",
            "ORDER BY w.published_at DESC,w.id DESC LIMIT #{limit}", "</script>"})
    List<WorkRow> authorWorks(@Param("actor") long actor, @Param("author") long author,
                              @Param("before") LocalDateTime before, @Param("beforeId") Long beforeId,
                              @Param("limit") int limit);

    @Select(CARD + VISIBLE + " AND w.id = #{work}")
    Optional<WorkRow> visible(@Param("actor") long actor, @Param("work") long work);

    @Select("SELECT w.public_submission_id " + VISIBLE + " AND w.id = #{work}")
    Optional<Long> visibleVersion(@Param("work") long work);

    @Insert("""
            INSERT INTO work_like (work_id, account_id) VALUES (#{work}, #{actor})
            ON DUPLICATE KEY UPDATE account_id = #{actor}
            """)
    void like(@Param("work") long work, @Param("actor") long actor);

    @Delete("DELETE FROM work_like WHERE work_id = #{work} AND account_id = #{actor}")
    void unlike(@Param("work") long work, @Param("actor") long actor);

    @Select("SELECT COUNT(*) FROM work_like WHERE work_id = #{work}")
    long likes(@Param("work") long work);

    @Select({"<script>",
            "SELECT c.id, c.author_id, a.login_name, c.body, c.created_at",
            "FROM comment c JOIN work w ON w.id = c.work_id JOIN account a ON a.id = c.author_id",
            "WHERE w.id = #{work} AND w.is_visible = TRUE AND", COMMENT_VISIBLE,
            "<if test='before != null'> AND (c.created_at &lt; #{before}",
            "OR (c.created_at = #{before} AND c.id &lt; #{beforeId}))</if>",
            "ORDER BY c.created_at DESC, c.id DESC LIMIT #{limit}", "</script>"})
    List<CommentRow> comments(@Param("work") long work, @Param("before") LocalDateTime before,
                              @Param("beforeId") Long beforeId, @Param("limit") int limit);

    @Insert("""
            INSERT INTO comment (work_id, author_id, publication_generation, body, status, reviewed_at)
            VALUES (#{work}, #{actor}, #{generation}, #{body}, 'APPROVED', CURRENT_TIMESTAMP(6))
            """)
    @Options(useGeneratedKeys = true, keyProperty = "key.id", keyColumn = "id")
    void comment(@Param("work") long work, @Param("actor") long actor, @Param("generation") BigInteger generation,
                 @Param("body") String body, @Param("key") GeneratedId key);

    @Select("SELECT COUNT(*) FROM comment WHERE id = #{comment} AND author_id = #{actor}")
    int ownsComment(@Param("comment") long comment, @Param("actor") long actor);

    @Update("UPDATE comment SET deleted_at = CURRENT_TIMESTAMP(6) WHERE id = #{comment} AND author_id = #{actor} AND deleted_at IS NULL")
    void deleteComment(@Param("comment") long comment, @Param("actor") long actor);

    @Select("SELECT id FROM account WHERE id=#{id} AND role='USER' AND status='ACTIVE' FOR UPDATE")
    Optional<Long> lockAuthor(long id);

    @Insert("""
            INSERT INTO account_follow(follower_id, followed_id) VALUES(#{actor}, #{author})
            ON DUPLICATE KEY UPDATE followed_id=#{author}
            """)
    void follow(@Param("actor") long actor, @Param("author") long author);

    @Delete("DELETE FROM account_follow WHERE follower_id=#{actor} AND followed_id=#{author}")
    void unfollow(@Param("actor") long actor, @Param("author") long author);

    record WorkRow(Long id, Long authorId, String loginName, String nickname, String avatarUrl, String title, String description, String upperLine,
                   String lowerLine, WorkCategory squareCategory, String theme, String rhymeStandard, Long templateVersionId, Long publicSubmissionId,
                   LocalDateTime publishedAt, boolean followedByMe, long likeCount, boolean likedByMe, long commentCount) {}

    record CommentRow(Long id, Long authorId, String loginName, String body, LocalDateTime createdAt) {}
}
