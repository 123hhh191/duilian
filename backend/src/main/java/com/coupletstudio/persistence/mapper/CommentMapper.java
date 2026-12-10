package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.Comment;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 读取评论及其所属作品、发布轮次和删除状态。 */
@Mapper
public interface CommentMapper {
    @Select("""
            SELECT `id`, `work_id`, `author_id`, `publication_generation`, `body`, `status`, `created_at`,
                   `reviewed_at`, `deleted_at`
            FROM `comment`
            WHERE `id` = #{id}
            """)
    Optional<Comment> findById(@Param("id") Long id);
}
