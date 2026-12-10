package com.coupletstudio.controller;

import com.coupletstudio.account.Accounts;
import com.coupletstudio.creation.CreationJobs;
import java.net.URI;
import java.security.Principal;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** 提交异步创作任务及查询本人任务，账号信息取自登录会话。 */
@RestController
@RequestMapping("/api/v1/creation/jobs")
public class CreationJobsController {
    private final Accounts accounts;
    private final CreationJobs jobs;

    public CreationJobsController(Accounts accounts, CreationJobs jobs) {
        this.accounts = accounts;
        this.jobs = jobs;
    }

    @PostMapping
    ResponseEntity<CreationJobs.Accepted> create(Principal principal, @RequestBody CreationJobs.Input body) {
        var accepted = jobs.submit(accounts.activeId(principal.getName()), body);
        return ResponseEntity.accepted().location(URI.create("/api/v1/creation/jobs/" + accepted.jobId())).body(accepted);
    }

    @GetMapping("/{jobId}")
    CreationJobs.Job get(Principal principal, @PathVariable long jobId) {
        return jobs.get(accounts.activeId(principal.getName()), jobId);
    }
}
