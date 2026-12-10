package com.coupletstudio.account;

import com.coupletstudio.web.ApiProblems;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.filter.OncePerRequestFilter;

/** 配置会话认证、CSRF、角色访问边界以及已封禁账号的会话失效。 */
@Configuration(proxyBeanMethods = false)
public class AccountSecurity {
    @Bean
    static PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    SecurityContextRepository securityContexts() { return new HttpSessionSecurityContextRepository(); }

    @Bean
    CsrfTokenRepository csrfTokens() { return new HttpSessionCsrfTokenRepository(); }

    @Bean
    SecurityFilterChain applicationSecurity(HttpSecurity http, ApiProblems problems, Accounts accounts,
                                             SecurityContextRepository contexts, CsrfTokenRepository csrf,
                                             Environment environment) throws Exception {
        // 兼容本地原型的调用方式，CSRF 豁免范围仅限 local 配置下的建议接口。
        boolean local = environment.matchesProfiles("local");
        http.formLogin(AbstractHttpConfigurer::disable).httpBasic(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .securityContext(config -> config.securityContextRepository(contexts))
                .csrf(config -> {
                    config.csrfTokenRepository(csrf);
                    if (local) config.ignoringRequestMatchers("/api/v1/creation/suggestions");
                })
                .exceptionHandling(config -> config
                        .authenticationEntryPoint((request, response, error) -> problems.write(request, response,
                                HttpStatus.UNAUTHORIZED, "AUTHENTICATION_REQUIRED", "请先登录。"))
                        .accessDeniedHandler((request, response, error) -> problems.write(request, response,
                                HttpStatus.FORBIDDEN, error instanceof CsrfException ? "CSRF_REJECTED" : "ACCESS_DENIED",
                                error instanceof CsrfException ? "请求令牌已失效，请刷新后重试。" : "当前账号没有该操作权限。")))
                .logout(config -> config.logoutUrl("/api/v1/auth/logout")
                        .logoutSuccessHandler((request, response, authentication) -> response.setStatus(204)))
                .authorizeHttpRequests(config -> {
                    config.requestMatchers(HttpMethod.GET, "/api/v1/health", "/api/v1/auth/csrf").permitAll()
                          .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login",
                                  "/api/v1/admin/auth/login", "/api/v1/analytics/page-views").permitAll()
                          .requestMatchers(HttpMethod.GET, "/api/v1/auth/me").authenticated();
                    if (local) config.requestMatchers(HttpMethod.POST, "/api/v1/creation/suggestions").permitAll();
                    config.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                          .anyRequest().hasRole("USER");
                })
                .addFilterAfter(new ActiveAccountFilter(accounts), SecurityContextHolderFilter.class);
        return http.build();
    }

    private static final class ActiveAccountFilter extends OncePerRequestFilter {
        private final Accounts accounts;

        private ActiveAccountFilter(Accounts accounts) { this.accounts = accounts; }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            // 已认证请求复查账号状态，封禁后已有 Cookie 对应的会话也会失效。
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && !(authentication instanceof AnonymousAuthenticationToken)
                    && accounts.findActive(authentication.getName()).isEmpty()) {
                var session = request.getSession(false);
                if (session != null) session.invalidate();
                SecurityContextHolder.clearContext();
            }
            chain.doFilter(request, response);
        }
    }
}
