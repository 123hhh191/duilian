package com.coupletstudio.controller;

import com.coupletstudio.account.Accounts;
import com.coupletstudio.governance.AdminGovernance;
import com.coupletstudio.governance.AdminReviews;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** 内容与账号处置接口，管理员身份由 Spring Security 的 /admin 规则验证。 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminGovernanceController {
    private final AdminGovernance admin;
    private final AdminReviews reviews;
    private final Accounts accounts;

    public AdminGovernanceController(AdminGovernance admin, AdminReviews reviews, Accounts accounts) {
        this.admin = admin;
        this.reviews = reviews;
        this.accounts = accounts;
    }

    record Reason(@NotBlank @Size(max=500) String reason) {}

    @GetMapping("/accounts")
    AdminGovernance.Page<AdminGovernance.Account> accounts(@RequestParam(required=false) String loginName,
            @RequestParam(required=false) String status, @RequestParam(required=false) String cursor,
            @RequestParam(required=false) Integer limit) {
        return admin.accounts(loginName,status,cursor,limit);
    }

    @PutMapping("/accounts/{id}/ban")
    AdminGovernance.Account ban(Principal principal,@PathVariable long id,@Valid @RequestBody Reason reason) {
        return admin.accountStatus(accounts.activeId(principal.getName()),id,true,reason.reason());
    }

    @PostMapping("/accounts/{id}/unban")
    AdminGovernance.Account unban(Principal principal,@PathVariable long id,@Valid @RequestBody Reason reason) {
        return admin.accountStatus(accounts.activeId(principal.getName()),id,false,reason.reason());
    }

    @GetMapping("/works")
    AdminGovernance.Page<AdminGovernance.Work> works(@RequestParam(required=false) Long authorId,
            @RequestParam(required=false) Boolean visible,@RequestParam(required=false) Boolean publicationRestricted,
            @RequestParam(required=false) String cursor,@RequestParam(required=false) Integer limit) {
        return admin.works(authorId,visible,publicationRestricted,cursor,limit);
    }

    @GetMapping("/works/{id}")
    AdminGovernance.Work work(@PathVariable long id) { return admin.work(id); }

    @PostMapping("/works/{id}/take-down")
    AdminGovernance.Work takeDown(Principal principal,@PathVariable long id,@Valid @RequestBody Reason reason) {
        return admin.restrict(accounts.activeId(principal.getName()),id,true,reason.reason());
    }

    @PostMapping("/works/{id}/restore-publication-eligibility")
    AdminGovernance.Work restore(Principal principal,@PathVariable long id,@Valid @RequestBody Reason reason) {
        return admin.restrict(accounts.activeId(principal.getName()),id,false,reason.reason());
    }

    @GetMapping("/comments")
    AdminGovernance.Page<AdminGovernance.Comment> comments(@RequestParam(required=false) Long workId,
            @RequestParam(required=false) Long authorId,@RequestParam(required=false) String reviewStatus,
            @RequestParam(required=false) Boolean deleted,@RequestParam(required=false) String cursor,
            @RequestParam(required=false) Integer limit) {
        return admin.comments(workId,authorId,reviewStatus,deleted,cursor,limit);
    }

    @PostMapping("/comments/{id}/remove")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(Principal principal,@PathVariable long id,@Valid @RequestBody Reason reason) {
        admin.removeComment(accounts.activeId(principal.getName()),id,reason.reason());
    }

    @GetMapping("/reviews")
    AdminGovernance.Page<AdminReviews.Review> reviews(@RequestParam(required=false) String type,
            @RequestParam(required=false) String status,@RequestParam(required=false) Long targetId,
            @RequestParam(required=false) String cursor,@RequestParam(required=false) Integer limit) {
        return reviews.list(type,status,targetId,cursor,limit);
    }

    @GetMapping("/reviews/{id}")
    AdminReviews.Detail review(@PathVariable String id) { return reviews.detail(id); }
}
