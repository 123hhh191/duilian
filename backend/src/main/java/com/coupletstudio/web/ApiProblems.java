package com.coupletstudio.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/** 统一输出控制器和安全过滤器的 Problem Details 响应。 */
@RestControllerAdvice
public class ApiProblems {
    private static final String REQUEST_ID = ApiProblems.class.getName() + ".requestId";
    private final ObjectMapper objectMapper;

    public ApiProblems(ObjectMapper objectMapper) { this.objectMapper = objectMapper; }

    @ExceptionHandler(ApiException.class)
    ProblemDetail apiException(ApiException error, HttpServletRequest request) {
        return problem(request, error.status(), error.code(), error.getMessage());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class})
    ProblemDetail invalidRequest(HttpServletRequest request) {
        return problem(request, HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "请求参数格式或长度不正确。");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ProblemDetail invalidTemplateSize(HttpServletRequest request) {
        return problem(request, HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_TEMPLATE_ASSET", "PNG 底图不能超过 8 MB。");
    }

    public void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status,
                      String code, String detail) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem(request, status, code, detail));
    }

    private static ProblemDetail problem(HttpServletRequest request, HttpStatus status, String code, String detail) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setProperty("code", code);
        body.setProperty("requestId", request.getAttribute(REQUEST_ID));
        return body;
    }

    @Component
    @Order(Ordered.HIGHEST_PRECEDENCE)
    static class RequestIdFilter extends OncePerRequestFilter {
        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            String requestId = UUID.randomUUID().toString();
            request.setAttribute(REQUEST_ID, requestId);
            response.setHeader("X-Request-Id", requestId);
            // 让响应和同一请求的日志共享关联号，请求结束后从线程上下文移除。
            try (var requestContext = MDC.putCloseable("requestId", requestId)) {
                chain.doFilter(request, response);
            }
        }
    }
}
