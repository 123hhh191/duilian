package com.coupletstudio.work;

import com.coupletstudio.persistence.GeneratedId;
import java.math.BigInteger;
import java.util.Optional;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 锁定作品的发布状态，维护投稿版本与当前公开版本之间的关联。 */
@Mapper
public interface PublicationMapper {
    String STATE = "SELECT id, draft_revision_id, latest_submission_id, public_submission_id, "
            + "publish_requested, publication_restricted, publication_generation FROM work ";

    @Select(STATE + "WHERE id = #{work} AND author_id = #{actor}")
    Optional<State> owned(@Param("actor") long actor, @Param("work") long work);

    @Select(STATE + "WHERE id = #{work} AND author_id = #{actor} FOR UPDATE")
    Optional<State> lockOwned(@Param("actor") long actor, @Param("work") long work);

    @Select(STATE + "WHERE id = #{work} AND is_visible = TRUE FOR UPDATE")
    Optional<State> lockVisible(@Param("work") long work);

    @Select("SELECT COALESCE(MAX(submission_no), 0) FROM work_submission WHERE work_id = #{work}")
    BigInteger lastNumber(@Param("work") long work);

    @Insert("""
            INSERT INTO work_submission (work_id, revision_id, submission_no, publication_generation,
                                         submission_type, status, reviewed_at)
            VALUES (#{work}, #{revision}, #{number}, #{generation}, #{type}, 'APPROVED', CURRENT_TIMESTAMP(6))
            """)
    @Options(useGeneratedKeys = true, keyProperty = "key.id", keyColumn = "id")
    void submit(@Param("work") long work, @Param("revision") long revision, @Param("number") BigInteger number,
                @Param("generation") BigInteger generation, @Param("type") String type, @Param("key") GeneratedId key);

    @Update("""
            UPDATE work SET latest_submission_id = #{submission}, public_submission_id = #{submission},
                published_at = CURRENT_TIMESTAMP(6), publish_requested = TRUE, updated_at = CURRENT_TIMESTAMP(6)
            WHERE id = #{work}
            """)
    void expose(@Param("work") long work, @Param("submission") long submission);

    @Update("""
            UPDATE work SET public_submission_id = NULL, published_at = NULL, publish_requested = FALSE,
                publication_generation = publication_generation + 1, updated_at = CURRENT_TIMESTAMP(6)
            WHERE id = #{work}
            """)
    void withdraw(@Param("work") long work);

    record State(long id, Long draftRevisionId, Long latestSubmissionId, Long publicSubmissionId,
                 boolean publishRequested, boolean publicationRestricted, BigInteger publicationGeneration) {}
}
