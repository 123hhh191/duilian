package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.ModelConfig;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 查询历史模型配置、锁定最新版本和插入新版本。 */
@Mapper
public interface ModelConfigMapper {
    String COLUMNS = "id, config_key, version_no, provider, model_name, endpoint, settings_json, "
            + "credential_ref, credential_ciphertext, created_at";

    @Select("""
            SELECT `id`, `config_key`, `version_no`, `provider`, `model_name`, `endpoint`,
                   `settings_json`, `credential_ref`, `credential_ciphertext`, `created_at`
            FROM `model_config`
            WHERE `id` = #{id}
            """)
    Optional<ModelConfig> findById(@Param("id") Long id);

    @Select({"<script>", "SELECT " + COLUMNS + " FROM model_config",
            "<where><if test=\"before != null\">id &lt; #{before}</if></where>",
            "ORDER BY id DESC LIMIT #{limit}", "</script>"})
    List<ModelConfig> list(@Param("before") Long before, @Param("limit") int limit);

    @Select("SELECT " + COLUMNS + " FROM model_config WHERE config_key = #{key} AND version_no = #{version}")
    Optional<ModelConfig> findVersion(@Param("key") String key, @Param("version") long version);

    @Select("SELECT version_no FROM model_config WHERE config_key = #{key} ORDER BY version_no DESC LIMIT 1 FOR UPDATE")
    Optional<Long> lockLatestVersion(@Param("key") String key);

    @Insert("""
            INSERT INTO model_config(config_key, version_no, provider, model_name, endpoint, settings_json, credential_ref)
            VALUES (#{key}, #{version}, #{provider}, #{modelName}, #{endpoint}, #{settings}, #{credentialRef})
            """)
    void insert(@Param("key") String key, @Param("version") long version, @Param("provider") String provider,
                @Param("modelName") String modelName, @Param("endpoint") String endpoint,
                @Param("settings") String settings, @Param("credentialRef") String credentialRef);
}
