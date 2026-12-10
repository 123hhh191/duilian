package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.GeneratedId;
import com.coupletstudio.persistence.entity.BannedWord;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.*;

/** 维护关键词词条，供管理端分页查看与修改启用状态。 */
@Mapper
public interface BannedWordMapper {
    String SELECT = "SELECT id, word, normalized_word, enabled, created_at, updated_at FROM banned_word ";

    @Select(SELECT + "WHERE id = #{id}")
    Optional<BannedWord> findById(@Param("id") Long id);

    @Select({"<script>", SELECT, "WHERE 1=1",
            "<if test='before != null'> AND id &lt; #{before}</if>",
            "<if test='keyword != null'> AND LOCATE(#{keyword}, normalized_word) &gt; 0</if>",
            "<if test='enabled != null'> AND enabled = #{enabled}</if>",
            "ORDER BY id DESC LIMIT #{limit}</script>"})
    List<BannedWord> list(@Param("before") Long before, @Param("keyword") String keyword,
                          @Param("enabled") Boolean enabled, @Param("limit") int limit);

    @Insert("INSERT INTO banned_word(word, normalized_word, enabled) VALUES(#{word}, #{normalized}, #{enabled})")
    @Options(useGeneratedKeys = true, keyProperty = "key.id", keyColumn = "id")
    void insert(@Param("word") String word, @Param("normalized") String normalized,
                @Param("enabled") boolean enabled, @Param("key") GeneratedId key);

    @Update("""
            UPDATE banned_word SET word = COALESCE(#{word}, word), normalized_word = COALESCE(#{normalized}, normalized_word),
            enabled = COALESCE(#{enabled}, enabled), updated_at = CURRENT_TIMESTAMP(6) WHERE id = #{id}
            """)
    int patch(@Param("id") long id, @Param("word") String word, @Param("normalized") String normalized,
              @Param("enabled") Boolean enabled);

    @Delete("DELETE FROM banned_word WHERE id = #{id}")
    int delete(@Param("id") long id);
}
