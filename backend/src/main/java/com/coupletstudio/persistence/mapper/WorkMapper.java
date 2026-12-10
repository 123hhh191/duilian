package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.Work;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 读取作品的作者、草稿修订以及最新投稿与公开投稿的指针。 */
@Mapper
public interface WorkMapper {
    @Select("""
            SELECT `id`, `author_id`, `draft_revision_id`, `latest_submission_id`, `public_submission_id`,
                   `publish_requested`, `publication_restricted`, `publication_generation`,
                   `published_at`, `is_visible`, `created_at`, `updated_at`
            FROM `work`
            WHERE `id` = #{id}
            """)
    Optional<Work> findById(@Param("id") Long id);
}
