package com.clauselens.utility;

import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.UUID;

/** Access to the per-request correlation id assigned by {@code RequestIdFilter}. */
public final class RequestIds {

    public static final String ATTRIBUTE = "clauselens.requestId";
    public static final String HEADER = "X-Request-Id";

    private RequestIds() {
    }

    public static String current() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            Object value = servletAttributes.getRequest().getAttribute(ATTRIBUTE);
            if (value instanceof String requestId && !requestId.isBlank()) {
                return requestId;
            }
        }
        return UUID.randomUUID().toString();
    }
}
