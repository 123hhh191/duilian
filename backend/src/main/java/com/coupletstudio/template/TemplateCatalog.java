package com.coupletstudio.template;

import com.coupletstudio.persistence.GeneratedId;
import com.coupletstudio.persistence.entity.TemplateVersion;
import com.coupletstudio.persistence.mapper.TemplateVersionMapper;
import com.coupletstudio.web.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** 区分当前可选模板与已经关联到作品的历史模板。 */
@Service
public class TemplateCatalog {
    private final TemplateCatalogMapper catalog;
    private final TemplateVersionMapper versions;
    private final TemplateAssets assets;
    private final ArtworkLayouts layouts;
    private final ObjectMapper json;

    public TemplateCatalog(TemplateCatalogMapper catalog, TemplateVersionMapper versions, TemplateAssets assets,
                           ArtworkLayouts layouts, ObjectMapper json) {
        this.catalog = catalog;
        this.versions = versions;
        this.assets = assets;
        this.layouts = layouts;
        this.json = json;
    }

    public List<AdminTemplate> adminList() {
        var slots = catalog.list().stream().collect(Collectors.toMap(TemplateCatalogMapper.CatalogRow::zodiacCode, Function.identity()));
        return Arrays.stream(Zodiac.values()).map(code -> describe(code, slots.get(code.name()))).toList();
    }

    public List<TemplateOption> options() {
        var slots = catalog.list().stream().collect(Collectors.toMap(TemplateCatalogMapper.CatalogRow::zodiacCode, Function.identity()));
        return Arrays.stream(Zodiac.values()).map(code -> slots.get(code.name()))
                .filter(row -> row != null && row.enabled() && row.currentVersionId() != null)
                .map(row -> new TemplateOption(row.templateId().toString(), row.zodiacCode(), row.currentVersionId().toString(),
                        row.canvasWidth(), row.canvasHeight())).toList();
    }

    @Transactional
    public AdminTemplate upload(String value, MultipartFile file) {
        Zodiac code = zodiac(value);
        var layout = layouts.template();
        var asset = assets.store(file, layout.width(), layout.height());
        catalog.ensureSlot(code.name());
        var slot = catalog.lockSlot(code.name()).orElseThrow();
        var generated = new GeneratedId();
        long versionNo = catalog.latestVersion(slot.id()) + 1;
        catalog.insertVersion(slot.id(), versionNo, asset.key(), asset.sha256(), layout.width(), layout.height(),
                layout.version(), json.valueToTree(layout).toString(), generated);
        catalog.replaceCurrent(slot.id(), generated.getId());
        return describe(code, catalog.describe(code.name()).orElseThrow());
    }

    @Transactional
    public AdminTemplate setEnabled(String value, boolean enabled) {
        Zodiac code = zodiac(value);
        var slot = catalog.lockSlot(code.name()).orElse(null);
        if (enabled && (slot == null || slot.currentVersionId() == null)) {
            throw new ApiException(HttpStatus.CONFLICT, "TEMPLATE_ASSET_REQUIRED", "请先上传该生肖的底图，再启用模板。");
        }
        if (slot == null) return describe(code, null);
        if (slot.enabled() != enabled) catalog.setEnabled(slot.id(), enabled);
        return describe(code, catalog.describe(code.name()).orElseThrow());
    }

    public TemplateVersion forAdmin(String value, long versionId) {
        var code = zodiac(value);
        var slot = catalog.describe(code.name()).orElseThrow(TemplateCatalog::notFound);
        return versions.findById(versionId).filter(version -> version.templateId().equals(slot.templateId()))
                .orElseThrow(TemplateCatalog::notFound);
    }

    public TemplateVersion forCurrentRender(JsonNode versionId) {
        Long id = parseId(versionId);
        return id == null ? null : catalog.selectable(id).orElseThrow(TemplateCatalog::unavailable);
    }

    public TemplateVersion forSavedRender(String versionId) {
        return versionId == null ? null : versions.findById(Long.valueOf(versionId)).orElseThrow(TemplateCatalog::notFound);
    }

    /** 必须在保存草稿的同一事务中调用。缺省保留原值，null 清除模板。 */
    public Long resolveForSave(JsonNode requested, Long currentVersion) {
        if (requested == null) return currentVersion;
        Long desired = parseId(requested);
        if (desired == null || desired.equals(currentVersion)) return desired;
        return catalog.lockSelectable(desired).orElseThrow(TemplateCatalog::unavailable).id();
    }

    private static Long parseId(JsonNode value) {
        if (value == null || value.isNull()) return null;
        if (!value.isTextual() || !value.asText().matches("[1-9][0-9]{0,18}")) throw invalidId();
        try { return Long.valueOf(value.asText()); }
        catch (NumberFormatException error) { throw invalidId(); }
    }

    private static Zodiac zodiac(String code) {
        try { return Zodiac.valueOf(code); }
        catch (IllegalArgumentException error) { throw notFound(); }
    }

    private static AdminTemplate describe(Zodiac code, TemplateCatalogMapper.CatalogRow row) {
        if (row == null) return new AdminTemplate(null, code.name(), false, null, null, null, null);
        return new AdminTemplate(row.templateId().toString(), code.name(), row.enabled(),
                row.currentVersionId() == null ? null : row.currentVersionId().toString(), row.canvasWidth(), row.canvasHeight(),
                row.updatedAt().toInstant(ZoneOffset.UTC));
    }

    private static ApiException invalidId() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "模板版本号必须为十进制字符串。");
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "模板版本或生肖槽位不存在。");
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.CONFLICT, "TEMPLATE_VERSION_UNAVAILABLE", "所选模板已替换或停用，请重新选择。");
    }

    enum Zodiac { RAT, OX, TIGER, RABBIT, DRAGON, SNAKE, HORSE, GOAT, MONKEY, ROOSTER, DOG, PIG }

    public record TemplateOption(String templateId, String zodiacCode, String templateVersionId, Long canvasWidth, Long canvasHeight) {}

    public record AdminTemplate(String templateId, String zodiacCode, boolean enabled, String currentVersionId,
                                Long canvasWidth, Long canvasHeight, Instant updatedAt) {}
}
