package com.clauselens.security;

import com.clauselens.config.AppProperties;
import com.clauselens.exception.ApiErrorWriter;
import com.clauselens.exception.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * CSRF defence for cookie-authenticated state changes: SameSite=Lax cookies plus an Origin
 * allow-list. A cross-site form post cannot set {@code Origin}, and a cross-site {@code fetch}
 * cannot forge it, so rejecting unsafe requests whose Origin/Referer is not the configured
 * frontend origin blocks CSRF without a token round-trip.
 *
 * <p>Non-browser clients (curl, Postman, tests) must send {@code Origin} explicitly; see
 * docs/PROJECT_CONTRACT.md.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class OriginCheckFilter extends OncePerRequestFilter {

    private final String allowedOrigin;
    private final ApiErrorWriter errorWriter;

    public OriginCheckFilter(AppProperties properties, ApiErrorWriter errorWriter) {
        this.allowedOrigin = stripTrailingSlash(properties.security().corsAllowedOrigin());
        this.errorWriter = errorWriter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String method = request.getMethod();
        return HttpMethod.GET.matches(method)
                || HttpMethod.HEAD.matches(method)
                || HttpMethod.OPTIONS.matches(method)
                || HttpMethod.TRACE.matches(method);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!isAllowed(request)) {
            errorWriter.write(response, ErrorCode.CSRF_ORIGIN_REJECTED,
                    "This request did not come from the ClauseLens app. Reload the page and try again.");
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean isAllowed(HttpServletRequest request) {
        String origin = request.getHeader("Origin");
        if (origin != null) {
            return allowedOrigin.equalsIgnoreCase(origin);
        }
        String referer = request.getHeader("Referer");
        if (referer == null) {
            return false;
        }
        return referer.equalsIgnoreCase(allowedOrigin)
                || referer.regionMatches(true, 0, allowedOrigin + "/", 0, allowedOrigin.length() + 1);
    }

    private static String stripTrailingSlash(String origin) {
        if (origin == null) {
            return "";
        }
        String value = origin.strip();
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
