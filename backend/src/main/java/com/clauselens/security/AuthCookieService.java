package com.clauselens.security;

import com.clauselens.config.AppProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * The session cookie: {@code cl_session}, HttpOnly, SameSite=Lax, Path=/, JWT value.
 * CSRF is enforced by {@link OriginCheckFilter} (Origin allow-list), not by a token cookie.
 */
@Component
public class AuthCookieService {

    public static final String SESSION_COOKIE = "cl_session";

    private final boolean secure;
    private final Duration ttl;

    public AuthCookieService(AppProperties properties) {
        this.secure = properties.security().cookieSecure();
        this.ttl = properties.security().jwtTtl();
    }

    public ResponseCookie sessionCookie(String token) {
        return base(SESSION_COOKIE, token).httpOnly(true).maxAge(ttl).build();
    }

    public ResponseCookie clearSessionCookie() {
        return base(SESSION_COOKIE, "").httpOnly(true).maxAge(Duration.ZERO).build();
    }

    public Optional<String> readSessionToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        for (Cookie cookie : cookies) {
            if (SESSION_COOKIE.equals(cookie.getName()) && cookie.getValue() != null
                    && !cookie.getValue().isBlank()) {
                return Optional.of(cookie.getValue());
            }
        }
        return Optional.empty();
    }

    private ResponseCookie.ResponseCookieBuilder base(String name, String value) {
        return ResponseCookie.from(name, value)
                .path("/")
                .secure(secure)
                .sameSite("Lax");
    }
}
