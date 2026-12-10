package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.BannedWord;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface BannedWordMapper {
    @Select("""
            SELECT `id`, `word`, `normalized_word`, `enabled`, `created_at`, `updated_at`
            FROM `banned_word`
            WHERE `id` = #{id}
            """)
    Optional<BannedWord> findById(@Param("id") Long id);
}
