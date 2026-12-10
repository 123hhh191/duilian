package com.coupletstudio.controller;

import com.coupletstudio.account.Accounts;
import com.coupletstudio.report.Reports;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** 普通用户只收到举报回执，复核和结案详情属于管理端。 */
@RestController
@RequestMapping("/api/v1")
public class ReportController {
    private final Accounts accounts;
    private final Reports reports;

    public ReportController(Accounts accounts, Reports reports) { this.accounts=accounts; this.reports=reports; }

    @PostMapping("/reports")
    ResponseEntity<Reports.Receipt> create(Principal principal, @RequestBody Reports.Input input) {
        var result=reports.create(accounts.activeId(principal.getName()),input);
        return ResponseEntity.status(result.created()? HttpStatus.ACCEPTED : HttpStatus.OK).body(result.receipt());
    }

    @GetMapping("/admin/reports")
    Reports.Page list(@RequestParam(required=false) Reports.Status status,
                      @RequestParam(required=false) Reports.Type targetType,
                      @RequestParam(required=false) String cursor, @RequestParam(required=false) Integer limit) {
        return reports.list(status,targetType,cursor,limit);
    }

    @GetMapping("/admin/reports/{reportId}")
    Reports.View detail(@PathVariable long reportId) { return reports.detail(reportId); }

    @PostMapping("/admin/reports/{reportId}/close")
    Reports.View close(Principal principal,@PathVariable long reportId,@RequestBody Reports.Close input) {
        return reports.close(accounts.activeId(principal.getName()),reportId,input);
    }
}
