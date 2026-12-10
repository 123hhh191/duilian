package com.coupletstudio.web;

import org.springframework.http.HttpStatus;

/** 携带稳定业务错误码和面向调用方的说明，由 ApiProblems 转成 HTTP 响应。 */
public final class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String detail) {
        super(detail);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() { return status; }
    public String code() { return code; }
}
