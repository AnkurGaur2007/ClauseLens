package com.clauselens.exception;

import com.clauselens.utility.RequestIds;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;

/**
 * Writes the standard envelope from inside servlet filters, where Spring MVC message
 * converters are not available.
 */
@Component
public class ApiErrorWriter {

    public void write(HttpServletResponse response, ErrorCode code, String message) throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(json(code.name(), message));
    }

    private String json(String code, String message) {
        return "{\"data\":null,\"error\":{\"code\":\"" + escape(code) + "\",\"message\":\"" + escape(message)
                + "\",\"details\":null},\"meta\":{\"requestId\":\"" + escape(RequestIds.current())
                + "\",\"timestamp\":\"" + Instant.now() + "\",\"page\":null}}";
    }

    private String escape(String value) {
        StringBuilder out = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.toString();
    }
}
