package com.coupletstudio.work;

import com.coupletstudio.account.Accounts;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** 提供个人草稿接口，请求只传作品内容和版本号，作者由当前会话确定。 */
@RestController
@RequestMapping("/api/v1/works")
public class PersonalWorksController {
    private final PersonalWorks works;
    private final Accounts accounts;

    public PersonalWorksController(PersonalWorks works, Accounts accounts) {
        this.works = works;
        this.accounts = accounts;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    PersonalWorks.View create(Principal principal, @Valid @RequestBody PersonalWorks.WorkInput input) {
        return works.create(accounts.activeId(principal.getName()), input);
    }

    @GetMapping
    PersonalWorks.Page list(Principal principal, @RequestParam(required = false) String cursor,
                            @RequestParam(required = false) Integer limit) {
        return works.list(accounts.activeId(principal.getName()), cursor, limit);
    }

    @GetMapping("/{workId}")
    PersonalWorks.View get(Principal principal, @PathVariable long workId) {
        return works.get(accounts.activeId(principal.getName()), workId);
    }

    @PutMapping("/{workId}")
    PersonalWorks.View update(Principal principal, @PathVariable long workId, @Valid @RequestBody PersonalWorks.WorkInput input) {
        return works.update(accounts.activeId(principal.getName()), workId, input);
    }
}
