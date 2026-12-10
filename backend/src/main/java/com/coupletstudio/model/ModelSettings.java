package com.coupletstudio.model;

import com.coupletstudio.persistence.entity.ModelConfig;
import com.coupletstudio.persistence.mapper.ActiveModelMapper;
import com.coupletstudio.persistence.mapper.ModelConfigMapper;
import com.coupletstudio.web.ApiException;
import com.coupletstudio.web.Cursors;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 管理不可变的模型配置版本，以及供新任务使用的活动版本指针。 */
@Service
public class ModelSettings {
    private static final byte SINGLETON = 1;
    private static final String CURSOR_SCOPE = "admin-model-configs:id-desc";
    private static final Set<String> CREATE_FIELDS = Set.of("configKey", "provider", "modelName", "endpoint", "settings");
    private static final Set<String> PATCH_FIELDS = Set.of("provider", "modelName", "endpoint", "settings");
    private final ModelConfigMapper versions;
    private final ActiveModelMapper active;
    private final DeepSeekClient client;
    private final ObjectMapper json;

    public ModelSettings(ModelConfigMapper versions, ActiveModelMapper active, DeepSeekClient client, ObjectMapper json) {
        this.versions = versions;
        this.active = active;
        this.client = client;
        this.json = json;
    }

    public ConfigPage list(String cursor, Integer limit) {
        int count = Cursors.pageSize(limit);
        Long before = null;
        if (cursor != null) {
            try { before = Long.valueOf(Cursors.decode(CURSOR_SCOPE, cursor)); }
            catch (NumberFormatException error) { throw Cursors.invalid(); }
        }
        var rows = versions.list(before, count + 1);
        var activeId = activeId();
        String next = rows.size() > count ? Cursors.encode(CURSOR_SCOPE, rows.get(count - 1).id().toString()) : null;
        return new ConfigPage(rows.stream().limit(count).map(config -> view(config, activeId)).toList(), next,
                activeId == null ? null : activeId.toString());
    }

    @Transactional
    public ConfigView create(ObjectNode input) {
        validateFields(input, CREATE_FIELDS);
        String key = required(input, "configKey");
        if (!key.matches("[a-zA-Z0-9_.-]{1,100}")) throw invalid("配置键只能使用字母、数字、下划线、句点或连字符。");
        return insert(key, 1, required(input, "provider"), required(input, "modelName"), required(input, "endpoint"),
                settings(input, null));
    }

    @Transactional
    public ConfigView patch(long id, ObjectNode input) {
        validateFields(input, PATCH_FIELDS);
        var base = requireConfig(id);
        // 锁住同一配置键的最新记录，再为变更分配新版本号。
        long version = versions.lockLatestVersion(base.configKey()).orElseThrow() + 1;
        return insert(base.configKey(), version, override(input, "provider", base.provider()),
                override(input, "modelName", base.modelName()), override(input, "endpoint", base.endpoint()),
                settings(input, base.settingsJson()));
    }

    @Transactional
    public String activate(long id) {
        requireConfig(id);
        if (!client.configured()) throw unavailable();
        // 一次写入切换活动指针，已经受理的任务仍引用各自保存的配置版本。
        active.activate(id);
        return Long.toString(id);
    }

    public void deactivate() { active.deactivate(); }

    public ModelConfig requireActiveConfig() {
        var config = Optional.ofNullable(activeId()).flatMap(versions::findById)
                .orElseThrow(() -> new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MODEL_NOT_CONFIGURED", "尚未启用创作模型。"));
        if (!client.configured()) throw unavailable();
        return config;
    }

    public ModelConfig requireConfig(long id) {
        return versions.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "配置不存在。"));
    }

    public int maxTokens(ModelConfig config) {
        var settings = parseSettings(config.settingsJson());
        return settings == null ? 1200 : settings.path("maxTokens").asInt(1200);
    }

    private ConfigView insert(String key, long version, String provider, String model, String endpoint, String settings) {
        if (!DeepSeekClient.PROVIDER.equals(provider) || !DeepSeekClient.MODEL.equals(model)
                || !DeepSeekClient.ENDPOINT.equals(endpoint)) throw invalid("首版仅支持已确认的 DeepSeek 官方地址和模型。");
        try {
            versions.insert(key, version, provider, model, endpoint, settings, DeepSeekClient.CREDENTIAL_REF);
        } catch (DuplicateKeyException error) {
            throw new ApiException(HttpStatus.CONFLICT, "MODEL_CONFIG_CONFLICT", "配置版本已存在，请刷新后重试。");
        }
        return view(versions.findVersion(key, version).orElseThrow(), activeId());
    }

    private ConfigView view(ModelConfig config, Long activeId) {
        return new ConfigView(config.id().toString(), config.configKey(), config.versionNo(), config.provider(),
                config.modelName(), config.endpoint(), parseSettings(config.settingsJson()), client.configured(),
                client.configured() ? "已配置" : null, config.id().equals(activeId));
    }

    private Long activeId() { return active.findById(SINGLETON).map(row -> row.modelConfigId()).orElse(null); }

    private JsonNode parseSettings(String value) {
        if (value == null) return null;
        try { return json.readTree(value); }
        catch (JsonProcessingException malformed) { throw new IllegalStateException("Invalid persisted model settings", malformed); }
    }

    private static void validateFields(ObjectNode body, Set<String> allowed) {
        if (body.isEmpty()) throw invalid("请提供要保存的模型配置。");
        for (var names = body.fieldNames(); names.hasNext();) {
            if (!allowed.contains(names.next())) throw invalid("请求包含不支持的模型配置字段。DeepSeek 凭据请在 API Key 配置中单独设置。");
        }
    }

    private static String settings(ObjectNode body, String fallback) {
        if (!body.has("settings")) return fallback;
        var value = body.get("settings");
        if (!value.isObject()) throw invalid("settings 必须为 JSON 对象。");
        if (!value.isEmpty()) {
            var tokens = value.path("maxTokens");
            if (value.size() != 1 || !tokens.isIntegralNumber() || !tokens.canConvertToInt()
                    || tokens.intValue() < 256 || tokens.intValue() > 4096) throw invalid("maxTokens 须为 256 至 4096 的整数。");
        }
        return value.toString();
    }

    private static String override(ObjectNode input, String field, String previous) {
        return input.has(field) ? required(input, field) : previous;
    }

    private static String required(ObjectNode input, String field) {
        var value = input.path(field);
        if (!value.isTextual() || value.asText().isBlank()) throw invalid(field + " 必须为非空文本。");
        return value.asText().strip();
    }

    private static ApiException invalid(String text) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", text);
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MODEL_UNAVAILABLE", "服务端未配置 DeepSeek 凭据。");
    }

    public record ConfigView(String id, String configKey, long versionNo, String provider, String modelName, String endpoint,
                             JsonNode settings, boolean credentialConfigured, String credentialMasked, boolean active) {}
    public record ConfigPage(List<ConfigView> items, String nextCursor, String activeConfigId) {}
}
