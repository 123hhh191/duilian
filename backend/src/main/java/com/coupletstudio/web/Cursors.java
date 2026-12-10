package com.coupletstudio.web;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.springframework.http.HttpStatus;

/** 将列表范围与分页边界编码在同一个游标中，解码时核对范围。 */
public final class Cursors {
    private Cursors() {}

    public static int pageSize(Integer limit) {
        if (limit == null) return 20;
        if (limit < 1 || limit > 100) throw invalid();
        return limit;
    }

    public static String encode(String scope, String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString((scope + "|" + value).getBytes(StandardCharsets.UTF_8));
    }

    public static String decode(String scope, String token) {
        if (token == null || token.isEmpty() || token.length() > 300) throw invalid();
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8);
            String prefix = scope + "|";
            if (!decoded.startsWith(prefix)) throw invalid();
            return decoded.substring(prefix.length());
        } catch (IllegalArgumentException error) {
            throw invalid();
        }
    }

    public static ApiException invalid() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "分页参数无效。");
    }
}
