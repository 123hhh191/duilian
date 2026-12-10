package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.SpringSession;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 按主键读取 Spring Session 会话元数据。 */
@Mapper
public interface SpringSessionMapper {
    @Select("""
            SELECT `PRIMARY_ID`, `SESSION_ID`, `CREATION_TIME`, `LAST_ACCESS_TIME`,
                   `MAX_INACTIVE_INTERVAL`, `EXPIRY_TIME`, `PRINCIPAL_NAME`
            FROM `SPRING_SESSION`
            WHERE `PRIMARY_ID` = #{primaryId}
            """)
    Optional<SpringSession> findById(@Param("primaryId") String primaryId);
}
