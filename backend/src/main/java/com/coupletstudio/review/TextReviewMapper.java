package com.coupletstudio.review;

import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 读取启用的关键词规则，并将审核决策与命中规则写入审核记录。 */
@Mapper
public interface TextReviewMapper {
    @Select("SELECT id, normalized_word FROM banned_word WHERE enabled = TRUE ORDER BY id")
    List<Keyword> enabledKeywords();

    @Insert("""
            INSERT INTO text_review_audit (actor_id, work_id, scope, decision, category, rule_id)
            VALUES (#{actor}, #{work}, #{scope}, #{decision}, #{category}, #{rule})
            """)
    void audit(@Param("actor") long actor, @Param("work") Long work, @Param("scope") String scope,
               @Param("decision") String decision, @Param("category") String category, @Param("rule") Long rule);

    @Insert("""
            INSERT INTO text_review_audit (actor_id, work_id, scope, decision, category, rule_id, matched_normalized_word)
            VALUES (#{actor}, #{work}, #{scope}, 'BLOCK', 'KEYWORD', #{rule}, #{word})
            """)
    void auditKeyword(@Param("actor") long actor, @Param("work") Long work, @Param("scope") String scope,
                      @Param("rule") long rule, @Param("word") String word);

    record Keyword(long id, String normalizedWord) {}
}
