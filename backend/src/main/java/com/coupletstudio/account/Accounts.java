package com.coupletstudio.account;

import com.coupletstudio.persistence.entity.Account;
import com.coupletstudio.persistence.mapper.AccountMapper;
import com.coupletstudio.web.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** 注册普通账号、校验登录凭据并初始化默认应用管理员。 */
@Service
public class Accounts {
    private static final Pattern LOGIN_NAME = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N}_.-]{2,99}");
    private final AccountMapper mapper;
    private final PasswordEncoder passwords;
    private final String invalidLoginHash;

    public Accounts(AccountMapper mapper, PasswordEncoder passwords) {
        this.mapper = mapper;
        this.passwords = passwords;
        this.invalidLoginHash = passwords.encode("unused-password-for-unknown-account");
    }

    public Account register(String loginName, String password) {
        String name = normalize(loginName);
        if (!LOGIN_NAME.matcher(name).matches() || password.length() < 8 || tooLong(password)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST",
                    "账号需为 3 至 100 个字，密码需至少 8 个字符且不超过 72 个字节。");
        }
        if ("root".equals(name)) {
            throw new ApiException(HttpStatus.CONFLICT, "LOGIN_NAME_TAKEN", "该账号已被使用。");
        }
        try {
            mapper.insert(name, passwords.encode(password), "USER");
        } catch (DuplicateKeyException error) {
            throw new ApiException(HttpStatus.CONFLICT, "LOGIN_NAME_TAKEN", "该账号已被使用。");
        }
        return mapper.findByLogin(name).orElseThrow();
    }

    public Account authenticate(String loginName, String password, String requiredRole) {
        if (tooLong(password)) throw invalidCredentials();
        Account account = mapper.findByLogin(normalize(loginName)).orElse(null);
        // 账号不存在时仍做同类型的密码哈希校验，减少响应时间暴露账号存在性的机会。
        String hash = account == null ? invalidLoginHash : account.passwordHash();
        boolean passwordMatches = passwords.matches(password, hash);
        if (!passwordMatches || account == null || !requiredRole.equals(account.role())) throw invalidCredentials();
        if (!"ACTIVE".equals(account.status())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_BANNED", "该账号已被封禁。");
        }
        return account;
    }

    public Optional<Account> findActive(String name) {
        return mapper.findByLogin(name).filter(account -> "ACTIVE".equals(account.status()));
    }

    public long activeId(String name) {
        return findActive(name).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED,
                "AUTHENTICATION_REQUIRED", "请先登录。")).id();
    }

    @Bean
    ApplicationRunner initializeAdministrator(@Value("${COUPLET_BOOTSTRAP_ADMIN_PASSWORD:}") String password) {
        // 仅在提供启动口令且 root 账号不存在时创建管理员，重启不会重置已有管理员口令。
        return arguments -> {
            if (password.isBlank()) return;
            var existing = mapper.findByLogin("root");
            if (existing.isPresent()) {
                if (!"ADMIN".equals(existing.orElseThrow().role())) {
                    throw new IllegalStateException("Cannot initialize administrator: root is already a regular account");
                }
                return;
            }
            if (tooLong(password)) throw new IllegalStateException("Initial administrator password exceeds 72 bytes");
            try {
                mapper.insert("root", passwords.encode(password), "ADMIN");
            } catch (DuplicateKeyException error) {
                if (mapper.findByLogin("root").filter(account -> "ADMIN".equals(account.role())).isEmpty()) throw error;
            }
        };
    }

    private static boolean tooLong(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > 72;
    }

    private static String normalize(String name) { return name.strip().toLowerCase(Locale.ROOT); }

    private static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "登录名或密码不正确。");
    }
}
