package com.coupletstudio.controller;

import com.coupletstudio.account.Accounts;
import com.coupletstudio.persistence.entity.Account;
import com.coupletstudio.web.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 账号、会话查询和两种角色的登录入口。注销由 Spring Security 处理。 */
@RestController
@RequestMapping("/api/v1")
public class AccountController {
    private final Accounts accounts;
    private final SecurityContextRepository contexts;
    private final CsrfTokenRepository csrf;

    public AccountController(Accounts accounts, SecurityContextRepository contexts, CsrfTokenRepository csrf) {
        this.accounts = accounts;
        this.contexts = contexts;
        this.csrf = csrf;
    }

    @GetMapping("/auth/csrf")
    CsrfView csrf(CsrfToken token) { return new CsrfView(token.getHeaderName(), token.getToken()); }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    AccountView register(@Valid @RequestBody Credentials credentials) {
        return AccountView.from(accounts.register(credentials.loginName(), credentials.password()));
    }

    @PostMapping("/auth/login")
    AccountView login(@Valid @RequestBody Credentials credentials, HttpServletRequest request, HttpServletResponse response) {
        return login(credentials, request, response, "USER");
    }

    @PostMapping("/admin/auth/login")
    AccountView adminLogin(@Valid @RequestBody Credentials credentials, HttpServletRequest request, HttpServletResponse response) {
        return login(credentials, request, response, "ADMIN");
    }

    @GetMapping("/auth/me")
    AccountView me(Principal principal) {
        return accounts.findActive(principal.getName()).map(AccountView::from)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "AUTHENTICATION_REQUIRED", "请先登录。"));
    }

    private AccountView login(Credentials credentials, HttpServletRequest request, HttpServletResponse response, String role) {
        Account account = accounts.authenticate(credentials.loginName(), credentials.password(), role);
        // 登录成功后轮换会话 ID，避免匿名阶段的会话 ID 在认证后继续使用。
        if (request.getSession(false) != null) request.changeSessionId();
        var authentication = UsernamePasswordAuthenticationToken.authenticated(account.loginName(), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + account.role())));
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        // 清除登录前的 CSRF 令牌，下次请求令牌接口时会生成新令牌。
        csrf.saveToken(null, request, response);
        return AccountView.from(account);
    }

    record Credentials(@NotBlank @Size(max = 100) String loginName, @NotBlank @Size(max = 72) String password) {}
    record CsrfView(String headerName, String token) {}

    record AccountView(String id, String loginName, String role, String status) {
        static AccountView from(Account account) {
            return new AccountView(account.id().toString(), account.loginName(), account.role(), account.status());
        }
    }
}
