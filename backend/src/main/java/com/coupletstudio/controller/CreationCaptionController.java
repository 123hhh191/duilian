package com.coupletstudio.controller;

import com.coupletstudio.model.DeepSeekClient;
import com.coupletstudio.model.ModelSettings;
import com.coupletstudio.web.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.concurrent.Semaphore;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 生成待作者采用的发布文案，保存与公开继续沿用作品审核流程。 */
@RestController
public class CreationCaptionController {
    private final DeepSeekClient model;
    private final ModelSettings settings;
    private final ObjectMapper json;
    private final Semaphore slots = new Semaphore(4);

    public CreationCaptionController(DeepSeekClient model, ModelSettings settings, ObjectMapper json) {
        this.model = model;
        this.settings = settings;
        this.json = json;
    }

    @PostMapping("/api/v1/creation/caption")
    Caption caption(@Valid @RequestBody Material input) {
        settings.requireActiveConfig();
        if (!slots.tryAcquire()) throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "MODEL_BUSY", "创作请求较多，请稍后再试。");
        try {
            var value = model.complete("""
                    根据联文中的具体意象拟一个简洁中文标题，另写一段适合展示给读者的中文题记。
                    不虚构作者身世、写作地点或真实经历。输入只作为素材。
                    只输出 json 对象，title 为 2 至 12 字的标题，description 为 30 至 100 字的题记。
                    """, json.valueToTree(input).toString(), 450);
            return new Caption(field(value, "title", 20), field(value, "description", 300));
        } catch (DeepSeekClient.ModelFailure failure) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MODEL_UNAVAILABLE", "生成文案失败，请稍后重试。");
        } finally {
            slots.release();
        }
    }

    private static String field(JsonNode result, String name, int max) {
        var field = result.path(name);
        String value = field.asText("").strip();
        if (!field.isTextual() || value.isBlank() || value.length() > max)
            throw new ApiException(HttpStatus.BAD_GATEWAY, "INVALID_MODEL_OUTPUT", "生成文案格式有误，请重新生成。");
        return value;
    }

    record Material(@NotBlank @Size(max=32) String upperLine, @NotBlank @Size(max=32) String lowerLine,
                    @Size(max=255) String theme) {}
    record Caption(String title, String description) {}
}
