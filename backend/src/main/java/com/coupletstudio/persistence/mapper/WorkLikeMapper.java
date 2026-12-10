package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.WorkLike;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 用作品编号与账号编号的联合主键查询点赞关系。 */
@Mapper
public interface WorkLikeMapper {
    @Select("""
            SELECT `work_id`, `account_id`, `created_at`
            FROM `work_like`
            WHERE `work_id` = #{workId}
              AND `account_id` = #{accountId}
            """)
    Optional<WorkLike> findById(
            @Param("workId") Long workId,
            @Param("accountId") Long accountId
    );
}
