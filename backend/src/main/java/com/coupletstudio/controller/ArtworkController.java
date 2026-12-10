package com.coupletstudio.controller;

import com.coupletstudio.account.Accounts;
import com.coupletstudio.template.ArtworkRenderer;
import com.coupletstudio.template.TemplateCatalog;
import com.coupletstudio.web.ApiException;
import com.coupletstudio.work.PersonalWorks;
import com.coupletstudio.work.Square;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.security.Principal;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** 未保存的作品使用当前模板，已保存的作品先校验作者，再读取其模板版本。 */
@RestController
@RequestMapping("/api/v1")
public class ArtworkController {
    private final TemplateCatalog templates;
    private final ArtworkRenderer renderer;
    private final PersonalWorks works;
    private final Accounts accounts;
    private final Square square;

    public ArtworkController(TemplateCatalog templates, ArtworkRenderer renderer, PersonalWorks works, Accounts accounts, Square square) {
        this.templates = templates;
        this.renderer = renderer;
        this.works = works;
        this.accounts = accounts;
        this.square = square;
    }

    @PostMapping("/creation/preview")
    ResponseEntity<byte[]> preview(@Valid @RequestBody Draft input) {
        return draft(input, true);
    }

    @PostMapping("/creation/png")
    ResponseEntity<byte[]> download(@Valid @RequestBody Draft input) {
        return draft(input, false);
    }

    @GetMapping("/works/{workId}/preview")
    ResponseEntity<byte[]> workPreview(Principal principal, @PathVariable long workId) {
        return saved(principal, workId, true);
    }

    @GetMapping("/works/{workId}/png")
    ResponseEntity<byte[]> workDownload(Principal principal, @PathVariable long workId) {
        return saved(principal, workId, false);
    }

    @GetMapping("/square/works/{workId}/preview")
    ResponseEntity<byte[]> squarePreview(Principal principal, @PathVariable long workId, @RequestParam long publicSubmissionId) {
        return publicImage(principal, workId, publicSubmissionId, true);
    }

    @GetMapping("/square/works/{workId}/png")
    ResponseEntity<byte[]> squareDownload(Principal principal, @PathVariable long workId, @RequestParam long publicSubmissionId) {
        return publicImage(principal, workId, publicSubmissionId, false);
    }

    @PostMapping("/admin/templates/{zodiacCode}/versions/{versionId}/preview")
    ResponseEntity<byte[]> adminPreview(@PathVariable String zodiacCode, @PathVariable long versionId,
                                        @RequestBody(required = false) Sample sample) {
        String upper = sample == null || sample.upperLine() == null ? "春满人间千门喜" : sample.upperLine();
        String lower = sample == null || sample.lowerLine() == null ? "福临庭院万象新" : sample.lowerLine();
        if (upper.isBlank() || lower.isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "请输入上下联。");
        return image(renderer.png(null, upper, lower, templates.forAdmin(zodiacCode, versionId), true), null);
    }

    private ResponseEntity<byte[]> draft(Draft input, boolean preview) {
        var version = templates.forCurrentRender(input.templateVersionId());
        return image(renderer.png(input.title(), input.upperLine(), input.lowerLine(), version, preview), preview ? null : "couplet.png");
    }

    /** 使用当前账号的作品和保存时的模板版本，以便重新导出历史作品。 */
    private ResponseEntity<byte[]> saved(Principal principal, long workId, boolean preview) {
        var work = works.get(accounts.activeId(principal.getName()), workId);
        var version = templates.forSavedRender(work.templateVersionId());
        return image(renderer.png(work.title(), work.upperLine(), work.lowerLine(), version, preview),
                preview ? null : "couplet-" + workId + ".png");
    }

    /** 渲染前后核对公开投稿编号，避免在作品撤回或改版后返回旧图。 */
    private ResponseEntity<byte[]> publicImage(Principal principal, long workId, long submission, boolean preview) {
        var work = square.detail(accounts.activeId(principal.getName()), workId);
        if (!work.publicSubmissionId().equals(Long.toString(submission))) {
            throw new ApiException(HttpStatus.CONFLICT, "PUBLIC_VERSION_CHANGED", "公开版本已更新，请刷新后重试。");
        }
        var version = templates.forSavedRender(work.templateVersionId());
        byte[] content = renderer.png(work.title(), work.upperLine(), work.lowerLine(), version, preview);
        square.requireVersion(workId, submission);
        return image(content, preview ? null : "couplet-" + workId + ".png");
    }

    private static ResponseEntity<byte[]> image(byte[] png, String filename) {
        var response = ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).cacheControl(CacheControl.noStore().cachePrivate());
        if (filename != null) response.header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(filename).build().toString());
        return response.body(png);
    }

    record Draft(String title, @NotBlank String upperLine, @NotBlank String lowerLine, JsonNode templateVersionId) {}
    record Sample(String upperLine, String lowerLine) {}
}
