package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.ActiveModel;
import java.util.Optional;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 通过单行指针查找或原子切换活动模型。 */
@Mapper
public interface ActiveModelMapper {
    @Select("""
            SELECT `id`, `model_config_id`, `updated_at`
            FROM `active_model`
            WHERE `id` = #{id}
            """)
    Optional<ActiveModel> findById(@Param("id") Byte id);

    @Insert("""
            INSERT INTO active_model (id, model_config_id) VALUES (1, #{configId})
            ON DUPLICATE KEY UPDATE model_config_id = #{configId}
            """)
    void activate(@Param("configId") long configId);

    @Delete("DELETE FROM active_model WHERE id = 1")
    void deactivate();
}
