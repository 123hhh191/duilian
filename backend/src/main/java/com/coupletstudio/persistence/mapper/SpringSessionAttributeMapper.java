package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.SpringSessionAttribute;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 按会话主键和属性名读取会话属性。会话生命周期由 Spring Session 管理。 */
@Mapper
public interface SpringSessionAttributeMapper {
    @Select("""
            SELECT `SESSION_PRIMARY_ID`, `ATTRIBUTE_NAME`, `ATTRIBUTE_BYTES`
            FROM `SPRING_SESSION_ATTRIBUTES`
            WHERE `SESSION_PRIMARY_ID` = #{sessionPrimaryId}
              AND `ATTRIBUTE_NAME` = #{attributeName}
            """)
    Optional<SpringSessionAttribute> findById(
            @Param("sessionPrimaryId") String sessionPrimaryId,
            @Param("attributeName") String attributeName
    );
}
