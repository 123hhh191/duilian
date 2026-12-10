package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.PageViewEvent;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 按主键读取页面浏览事件及其页面和账号信息。 */
@Mapper
public interface PageViewEventMapper {
    @Select("""
            SELECT `event_id`, `page_key`, `account_id`, `created_at`
            FROM `page_view_event`
            WHERE `event_id` = #{eventId}
            """)
    Optional<PageViewEvent> findById(@Param("eventId") byte[] eventId);
}
