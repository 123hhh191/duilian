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
    String VIEW = "SELECT w.id, r.upper_line, r.lower_line, r.title, r.description, r.theme, r.rhyme_standard, "
            + "r.revision_no, r.template_version_id, w.created_at, w.updated_at "
            + "FROM work w JOIN work_revision r ON r.id = w.draft_revision_id AND r.work_id = w.id ";

    @Select(VIEW + "WHERE w.id = #{id} AND w.author_id = #{author}")
    Optional<Row> findOwned(@Param("author") long author, @Param("id") long id);

    @Select(VIEW + "WHERE w.id = #{id} AND w.author_id = #{author} FOR UPDATE")
    Optional<Row> lockOwned(@Param("author") long author, @Param("id") long id);

    // 以更新时间和作品 ID 共同划分页边界，时间相同的记录仍有稳定顺序。
    @Select({"<script>", VIEW, "WHERE w.author_id = #{author}",
            "<if test=\"beforeTime != null\"> AND (w.updated_at &lt; #{beforeTime}",
            "OR (w.updated_at = #{beforeTime} AND w.id &lt; #{beforeId}))</if>",
            "ORDER BY w.updated_at DESC, w.id DESC LIMIT #{limit}", "</script>"})
    List<Row> list(@Param("author") long author, @Param("beforeTime") LocalDateTime beforeTime,
                   @Param("beforeId") Long beforeId, @Param("limit") int limit);

    @Insert("INSERT INTO work (author_id) VALUES (#{author})")
    @Options(useGeneratedKeys = true, keyProperty = "key.id", keyColumn = "id")
    void createWork(@Param("author") long author, @Param("key") GeneratedId key);

    @Insert("""
            INSERT INTO work_revision (work_id, revision_no, upper_line, lower_line, title, description,
                                       theme, rhyme_standard, template_version_id)
            VALUES (#{id}, #{version}, #{input.upperLine}, #{input.lowerLine}, #{input.title}, #{input.description},
                    #{input.theme}, #{input.rhymeStandard}, #{templateVersion})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "key.id", keyColumn = "id")
    void createRevision(@Param("id") long id, @Param("version") BigInteger version,
                        @Param("input") PersonalWorks.WorkInput input, @Param("templateVersion") Long templateVersion,
                        @Param("key") GeneratedId key);

    @Update("UPDATE work SET draft_revision_id = #{revision}, updated_at = CURRENT_TIMESTAMP(6) WHERE id = #{id}")
    void setRevision(@Param("id") long id, @Param("revision") long revision);

    record Row(Long id, String upperLine, String lowerLine, String title, String description, String theme,
               String rhymeStandard, BigInteger revisionNo, Long templateVersionId,
               LocalDateTime createdAt, LocalDateTime updatedAt) {}
}
