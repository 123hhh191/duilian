package com.coupletstudio.controller;

import com.coupletstudio.template.TemplateCatalog;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** 用户读取当前可选模板，管理员管理各生肖槽位的底图版本。 */
@RestController
@RequestMapping("/api/v1")
public class TemplateController {
    private final TemplateCatalog templates;

    public TemplateController(TemplateCatalog templates) {
        this.templates = templates;
    }

    @GetMapping("/templates")
    Items<TemplateCatalog.TemplateOption> options() {
        return new Items<>(templates.options());
    }

    @GetMapping("/admin/templates")
    Items<TemplateCatalog.AdminTemplate> adminList() {
        return new Items<>(templates.adminList());
    }

    @PostMapping(path = "/admin/templates/{zodiacCode}/versions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    TemplateCatalog.AdminTemplate upload(@PathVariable String zodiacCode, @RequestPart("asset") MultipartFile asset) {
        return templates.upload(zodiacCode, asset);
    }

    @PatchMapping("/admin/templates/{zodiacCode}")
    TemplateCatalog.AdminTemplate enable(@PathVariable String zodiacCode, @Valid @RequestBody Status status) {
        return templates.setEnabled(zodiacCode, status.enabled());
    }

    record Items<T>(List<T> items) {}
    record Status(@NotNull Boolean enabled) {}
}
