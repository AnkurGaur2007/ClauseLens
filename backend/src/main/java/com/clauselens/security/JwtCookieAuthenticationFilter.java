package com.clauselens.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/** Reads the HttpOnly session cookie and populates the security context. Stateless: no session. */
@Component
public class JwtCookieAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenService tokenService;
    private final AuthCookieService cookies;

    public JwtCookieAuthenticationFilter(JwtTokenService tokenService, AuthCookieService cookies) {
        this.tokenService = tokenService;
        this.cookies = cookies;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            cookies.readSessionToken(request).ifPresent(token -> tokenService.parse(token)
                    .ifPresentOrElse(
                            principal -> {
                                var authentication = UsernamePasswordAuthenticationToken.authenticated(
                                        principal, null,
                                        List.of(new SimpleGrantedAuthority("ROLE_" + principal.role())));
                                authentication.setDetails(
                                        new WebAuthenticationDetailsSource().buildDetails(request));
                                SecurityContextHolder.getContext().setAuthentication(authentication);
                            },
                            () -> response.addHeader(HttpHeaders.SET_COOKIE,
                                    cookies.clearSessionCookie().toString())));
        }
        chain.doFilter(request, response);
    }
}
