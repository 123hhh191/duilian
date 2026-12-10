package com.coupletstudio.controller;

import com.coupletstudio.model.ModelSettings;
import com.coupletstudio.model.DeepSeekCredential;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** 管理模型配置版本和当前启用的版本。凭据只以配置状态呈现。 */
@RestController
@RequestMapping("/api/v1/admin/model-configs")
public class ModelConfigController {
    private final ModelSettings settings;

    private final DeepSeekCredential credential;

    public ModelConfigController(ModelSettings settings, DeepSeekCredential credential) {
        this.settings = settings;
        this.credential = credential;
    }

    @GetMapping("/credential")
    Map<String, String> credentialStatus() { return Map.of("source", credential.source()); }

    @PutMapping("/credential")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void saveCredential(@RequestBody ObjectNode body) {
        credential.save(body.path("apiKey").textValue());
    }

    @DeleteMapping("/credential")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clearCredential() { credential.clear(); }

    @GetMapping
    ModelSettings.ConfigPage list(@RequestParam(required = false) String cursor, @RequestParam(required = false) Integer limit) {
        return settings.list(cursor, limit);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ModelSettings.ConfigView create(@RequestBody ObjectNode body) { return settings.create(body); }

    @PatchMapping("/{configId}")
    @ResponseStatus(HttpStatus.CREATED)
    ModelSettings.ConfigView patch(@PathVariable long configId, @RequestBody ObjectNode body) { return settings.patch(configId, body); }

    @PutMapping("/active")
    Map<String, String> activate(@RequestBody Activation body) { return Map.of("activeConfigId", settings.activate(body.configId())); }

    @DeleteMapping("/active")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deactivate() { settings.deactivate(); }

    record Activation(long configId) {}
}
