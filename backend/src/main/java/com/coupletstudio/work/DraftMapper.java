package com.coupletstudio.work;

import com.coupletstudio.persistence.GeneratedId;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 按作者查询当前草稿，写入时在事务中追加修订并切换草稿指针。 */
@Mapper
public interface DraftMapper {
    String VIEW = "SELECT w.id, r.id AS revision_id, r.upper_line, r.lower_line, r.title, r.description, r.theme, r.rhyme_standard, "
            + "r.revision_no, r.template_version_id, r.square_category, r.square_meaning, r.square_animal, r.square_form, r.text_checked_at, w.created_at, w.updated_at, "
            + "w.public_submission_id, w.publish_requested, w.publication_restricted, "
            + "s.id AS latest_submission_id, sr.revision_no AS submitted_revision_no, s.status AS review_status, s.reviewed_at, w.publication_generation "
            + "FROM work w JOIN work_revision r ON r.id = w.draft_revision_id AND r.work_id = w.id "
            + "LEFT JOIN work_submission s ON s.id = w.latest_submission_id AND s.work_id = w.id "
            + "LEFT JOIN work_revision sr ON sr.id = s.revision_id AND sr.work_id = w.id ";

    @Select(VIEW + "WHERE w.id = #{id} AND w.author_id = #{author}")
    Optional<Row> findOwned(@Param("author") long author, @Param("id") long id);

    // 以更新时间和作品 ID 共同划分页边界，时间相同的记录仍有稳定顺序。
    @Select({"<script>", VIEW, "WHERE w.author_id = #{author}",
            "<if test='draftsOnly'> AND NOT EXISTS (SELECT 1 FROM work_submission published",
            "WHERE published.id = w.public_submission_id AND published.revision_id = w.draft_revision_id)</if>",
            "<if test=\"beforeTime != null\"> AND (w.updated_at &lt; #{beforeTime}",
            "OR (w.updated_at = #{beforeTime} AND w.id &lt; #{beforeId}))</if>",
            "ORDER BY w.updated_at DESC, w.id DESC LIMIT #{limit}", "</script>"})
    List<Row> list(@Param("author") long author, @Param("draftsOnly") boolean draftsOnly, @Param("beforeTime") LocalDateTime beforeTime,
                   @Param("beforeId") Long beforeId, @Param("limit") int limit);

    @Insert("INSERT INTO work (author_id) VALUES (#{author})")
    @Options(useGeneratedKeys = true, keyProperty = "key.id", keyColumn = "id")
    void createWork(@Param("author") long author, @Param("key") GeneratedId key);

    @Insert("""
            INSERT INTO work_revision (work_id, revision_no, upper_line, lower_line, title, description,
                                       theme, rhyme_standard, template_version_id, square_category, square_meaning, square_animal, square_form, text_checked_at)
            VALUES (#{id}, #{version}, #{input.upperLine}, #{input.lowerLine}, #{input.title}, #{input.description},
                    #{input.theme}, #{input.rhymeStandard}, #{templateVersion}, #{category.topic}, #{category.meaning}, #{category.animal}, #{category.form}, CURRENT_TIMESTAMP(6))
            """)
    @Options(useGeneratedKeys = true, keyProperty = "key.id", keyColumn = "id")
    void createRevision(@Param("id") long id, @Param("version") BigInteger version,
                        @Param("input") PersonalWorks.WorkInput input, @Param("templateVersion") Long templateVersion,
                        @Param("category") WorkTags category, @Param("key") GeneratedId key);

    @Select("SELECT revision_id FROM work_submission WHERE work_id=#{id} AND id=#{submission}")
    long publishedRevision(@Param("id") long id, @Param("submission") long submission);

    @Select("SELECT MAX(revision_no) FROM work_revision WHERE work_id=#{id}")
    BigInteger latestRevisionNumber(long id);

    @Update("UPDATE work SET draft_revision_id = #{revision}, updated_at = CURRENT_TIMESTAMP(6) WHERE id = #{id}")
    void setRevision(@Param("id") long id, @Param("revision") Long revision);

    @Update("UPDATE work_revision SET text_checked_at = CURRENT_TIMESTAMP(6), square_category = #{category.topic}, square_meaning=#{category.meaning}, square_animal=#{category.animal}, square_form=#{category.form} WHERE id = #{revision}")
    void noteChecked(@Param("revision") long revision, @Param("category") WorkTags category);

    record Row(Long id, Long revisionId, String upperLine, String lowerLine, String title, String description, String theme,
               String rhymeStandard, BigInteger revisionNo, Long templateVersionId, WorkCategory squareCategory, WorkTags.Meaning squareMeaning, WorkTags.Animal squareAnimal, WorkTags.Form squareForm, LocalDateTime textCheckedAt,
               LocalDateTime createdAt, LocalDateTime updatedAt, Long publicSubmissionId, boolean publishRequested,
               boolean publicationRestricted, Long latestSubmissionId, BigInteger submittedRevisionNo,
               String reviewStatus, LocalDateTime reviewedAt, BigInteger publicationGeneration) {
        WorkTags tags() {
            return squareMeaning == null ? null : new WorkTags(squareCategory, squareMeaning, squareAnimal, squareForm);
        }

        PersonalWorks.WorkInput input() {
            return new PersonalWorks.WorkInput(upperLine, lowerLine, title, description, theme, rhymeStandard, null, null);
        }
    }
}
