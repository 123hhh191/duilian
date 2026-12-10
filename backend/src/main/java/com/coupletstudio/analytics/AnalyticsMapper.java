package com.coupletstudio.analytics;

import com.coupletstudio.work.SquareMapper;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 按事件编号去重记录浏览，并为管理看板汇总访问量、公开作品数和待处理举报数。 */
@Mapper
public interface AnalyticsMapper {
    @Insert("""
            INSERT INTO page_view_event(event_id, page_key, account_id) VALUES(#{id}, #{page}, #{actor})
            ON DUPLICATE KEY UPDATE event_id = #{id}
            """)
    void record(@Param("id") byte[] id, @Param("page") String page, @Param("actor") Long actor);

    @Select("SELECT (SELECT COUNT(*) FROM page_view_event) AS page_views, (SELECT COUNT(*) "
            + SquareMapper.VISIBLE + ") AS visible_works, "
            + "(SELECT COUNT(*) FROM account WHERE role='USER') AS registered_users, "
            + "(SELECT COUNT(*) FROM report WHERE status <> 'CLOSED') AS pending_reports")
    Stats stats();

    @Select("""
            SELECT CAST(created_at AS DATE) AS day_key, COUNT(*) AS visits
            FROM page_view_event WHERE created_at >= #{start}
            GROUP BY CAST(created_at AS DATE) ORDER BY day_key
            """)
    List<DailyVisits> daily(LocalDate start);

    record Stats(long pageViews, long visibleWorks, long registeredUsers, long pendingReports) {}
    record DailyVisits(LocalDate dayKey, long visits) {}
}
