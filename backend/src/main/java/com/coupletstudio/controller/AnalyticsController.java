package com.coupletstudio.controller;

import com.coupletstudio.account.Accounts;
import com.coupletstudio.analytics.AnalyticsMapper;
import com.coupletstudio.web.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.nio.ByteBuffer;
import java.security.Principal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AnalyticsController {
    private final AnalyticsMapper analytics;
    private final Accounts accounts;

    public AnalyticsController(AnalyticsMapper analytics, Accounts accounts) {
        this.analytics = analytics;
        this.accounts = accounts;
    }

    enum Page { LOGIN, SQUARE, PUBLISH, PROFILE }
    record Visit(@NotNull UUID eventId, @NotNull Page pageKey) {}

    /** 页面枚举限制上报范围；受限页面同时核对当前账号的角色。 */
    @PostMapping("/analytics/page-views")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void record(@Valid @RequestBody Visit visit, Principal principal) {
        var actor = principal == null ? null : accounts.findActive(principal.getName()).orElse(null);
        if (visit.pageKey() != Page.LOGIN) {
            if (actor == null) throw new ApiException(HttpStatus.UNAUTHORIZED, "AUTHENTICATION_REQUIRED", "请先登录。");
            if (!"USER".equals(actor.role())) throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "此页面属于普通用户。");
        }
        var id = visit.eventId();
        byte[] key = ByteBuffer.allocate(16).putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits()).array();
        analytics.record(key, visit.pageKey().name(), actor == null ? null : actor.id());
    }

    @GetMapping("/admin/stats")
    AnalyticsMapper.Stats stats() { return analytics.stats(); }

    @GetMapping("/admin/stats/daily")
    List<AnalyticsMapper.DailyVisits> daily() { return analytics.daily(LocalDate.now(ZoneOffset.UTC).minusDays(6)); }
}
