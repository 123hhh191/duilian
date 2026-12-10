package com.coupletstudio.controller;

import com.coupletstudio.account.Accounts;
import com.coupletstudio.work.PersonalWorks;
import com.coupletstudio.work.Publications;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** 提供个人草稿接口，请求只传作品内容和版本号，作者由当前会话确定。 */
@RestController
@RequestMapping("/api/v1/works")
public class PersonalWorksController {
    private final PersonalWorks works;
    private final Accounts accounts;
    private final Publications publications;

    public PersonalWorksController(PersonalWorks works, Accounts accounts, Publications publications) {
        this.works = works;
        this.accounts = accounts;
        this.publications = publications;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    PersonalWorks.View create(Principal principal, @Valid @RequestBody PersonalWorks.WorkInput input) {
        return works.create(accounts.activeId(principal.getName()), input);
    }

    @GetMapping
    PersonalWorks.Page list(Principal principal, @RequestParam(required = false) String cursor,
                            @RequestParam(required = false) Integer limit, @RequestParam(defaultValue = "false") boolean draftsOnly) {
        return works.list(accounts.activeId(principal.getName()), cursor, limit, draftsOnly);
    }

    @GetMapping("/{workId}")
    PersonalWorks.View get(Principal principal, @PathVariable long workId) {
        return works.get(accounts.activeId(principal.getName()), workId);
    }

    @DeleteMapping("/{workId}/draft")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteDraft(Principal principal, @PathVariable long workId, @RequestParam String draftVersion) {
        works.deleteDraft(accounts.activeId(principal.getName()), workId, draftVersion);
    }

    @PutMapping("/{workId}")
    PersonalWorks.View update(Principal principal, @PathVariable long workId, @Valid @RequestBody PersonalWorks.WorkInput input) {
        return works.update(accounts.activeId(principal.getName()), workId, input);
    }

    @PostMapping("/{workId}/publish")
    @ResponseStatus(HttpStatus.ACCEPTED)
    Publications.Submission publish(Principal principal, @PathVariable long workId, @Valid @RequestBody Publish input) {
        return publications.publish(accounts.activeId(principal.getName()), workId, input.draftVersion());
    }

    @DeleteMapping("/{workId}/publication")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void withdraw(Principal principal, @PathVariable long workId) {
        publications.withdraw(accounts.activeId(principal.getName()), workId);
    }

    record Publish(@NotBlank String draftVersion) {}
}
