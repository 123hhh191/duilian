package com.coupletstudio.template;

import com.coupletstudio.persistence.GeneratedId;
import com.coupletstudio.persistence.entity.TemplateVersion;
import com.coupletstudio.persistence.entity.ZodiacTemplate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 读取生肖与当前底图版本的关联，维护版本目录及模板启用状态。 */
@Mapper
public interface TemplateCatalogMapper {
    String CATALOG = "SELECT z.id AS template_id, z.zodiac_code, z.enabled, z.current_version_id, "
            + "v.canvas_width, v.canvas_height, z.updated_at FROM zodiac_template z "
            + "LEFT JOIN template_version v ON v.id = z.current_version_id AND v.template_id = z.id";
    String SELECTABLE = "SELECT v.* FROM template_version v JOIN zodiac_template z ON z.id = v.template_id "
            + "WHERE v.id = #{versionId} AND z.enabled = TRUE AND z.current_version_id = v.id";

    @Select(CATALOG)
    List<CatalogRow> list();

    @Select(CATALOG + " WHERE z.zodiac_code = #{code}")
    Optional<CatalogRow> describe(@Param("code") String code);

    @Insert("""
            INSERT INTO zodiac_template (zodiac_code, enabled) VALUES (#{code}, FALSE)
            ON DUPLICATE KEY UPDATE zodiac_code = #{code}
            """)
    void ensureSlot(@Param("code") String code);

    @Select("""
            SELECT id, zodiac_code, enabled, current_version_id, created_at, updated_at
            FROM zodiac_template WHERE zodiac_code = #{code} FOR UPDATE
            """)
    Optional<ZodiacTemplate> lockSlot(@Param("code") String code);

    @Select("SELECT COALESCE(MAX(version_no), 0) FROM template_version WHERE template_id = #{templateId}")
    long latestVersion(@Param("templateId") long templateId);

    @Insert("""
            INSERT INTO template_version (template_id, version_no, asset_key, asset_sha256,
                                          canvas_width, canvas_height, layout_version, layout_json)
            VALUES (#{templateId}, #{version}, #{assetKey}, #{hash}, #{width}, #{height}, #{layoutVersion}, #{layoutJson})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "key.id", keyColumn = "id")
    void insertVersion(@Param("templateId") long templateId, @Param("version") long version,
                       @Param("assetKey") String assetKey, @Param("hash") byte[] hash,
                       @Param("width") int width, @Param("height") int height,
                       @Param("layoutVersion") String layoutVersion, @Param("layoutJson") String layoutJson,
                       @Param("key") GeneratedId key);

    @Update("UPDATE zodiac_template SET current_version_id = #{versionId}, updated_at = CURRENT_TIMESTAMP(6) WHERE id = #{id}")
    void replaceCurrent(@Param("id") long id, @Param("versionId") long versionId);

    @Update("UPDATE zodiac_template SET enabled = #{enabled}, updated_at = CURRENT_TIMESTAMP(6) WHERE id = #{id}")
    void setEnabled(@Param("id") long id, @Param("enabled") boolean enabled);

    @Select(SELECTABLE)
    Optional<TemplateVersion> selectable(@Param("versionId") long versionId);

    // 保存个人稿时与模板启停、替换串行，避免初次引用已经失效的版本。
    @Select(SELECTABLE + " FOR UPDATE")
    Optional<TemplateVersion> lockSelectable(@Param("versionId") long versionId);

    record CatalogRow(Long templateId, String zodiacCode, boolean enabled, Long currentVersionId,
                      Long canvasWidth, Long canvasHeight, LocalDateTime updatedAt) {}
}
