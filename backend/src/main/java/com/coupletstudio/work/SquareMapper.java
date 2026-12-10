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

@Mapper
public interface SquareMapper {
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
            SELECT w.id, w.author_id, a.login_name, r.title, r.description, r.upper_line, r.lower_line,
                   r.theme, r.rhyme_standard, r.template_version_id, w.public_submission_id, w.published_at,
                   (SELECT COUNT(*) FROM work_like l WHERE l.work_id = w.id) AS like_count,
                   EXISTS (SELECT 1 FROM work_like l WHERE l.work_id = w.id AND l.account_id = #{actor}) AS liked_by_me,
                   (SELECT COUNT(*) FROM comment c WHERE c.work_id = w.id AND
            """ + COMMENT_VISIBLE + ") AS comment_count ";

    @Select({"<script>", CARD, VISIBLE,
            "<if test='before != null'> AND (w.published_at &lt; #{before}",
            "OR (w.published_at = #{before} AND w.id &lt; #{beforeId}))</if>",
            "ORDER BY w.published_at DESC, w.id DESC LIMIT #{limit}", "</script>"})
    List<WorkRow> list(@Param("actor") long actor, @Param("before") LocalDateTime before,
                       @Param("beforeId") Long beforeId, @Param("limit") int limit);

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

    record WorkRow(Long id, Long authorId, String loginName, String title, String description, String upperLine,
                   String lowerLine, String theme, String rhymeStandard, Long templateVersionId, Long publicSubmissionId,
                   LocalDateTime publishedAt, long likeCount, boolean likedByMe, long commentCount) {}

    record CommentRow(Long id, Long authorId, String loginName, String body, LocalDateTime createdAt) {}
}
