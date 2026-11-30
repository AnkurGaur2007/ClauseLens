package com.clauselens.controller;

import com.clauselens.dto.ApiEnvelope;
import com.clauselens.dto.ApiError;
import com.clauselens.dto.LoginRequest;
import com.clauselens.dto.RegisterRequest;
import com.clauselens.dto.UserResponse;
import com.clauselens.exception.ErrorCode;
import com.clauselens.security.AuthCookieService;
import com.clauselens.security.AuthPrincipal;
import com.clauselens.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthCookieService cookies;

    public AuthController(AuthService authService, AuthCookieService cookies) {
        this.authService = authService;
        this.cookies = cookies;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiEnvelope<UserResponse>> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        AuthService.IssuedSession session = authService.register(request, httpRequest.getRemoteAddr());
        return sessionResponse(session, httpResponse, HttpStatus.CREATED);
    }

    @PostMapping("/login")
    public ResponseEntity<ApiEnvelope<UserResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        AuthService.IssuedSession session = authService.login(request, httpRequest.getRemoteAddr());
        return sessionResponse(session, httpResponse, HttpStatus.OK);
    }

    @GetMapping("/me")
    public ResponseEntity<ApiEnvelope<UserResponse>> me(
            @AuthenticationPrincipal AuthPrincipal principal,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiEnvelope.error(new ApiError(
                    ErrorCode.AUTH_REQUIRED.name(), "Sign in to continue.", null)));
        }
        UserResponse user = authService.requireUser(principal.userId());
        return ResponseEntity.ok(ApiEnvelope.ok(user));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletResponse httpResponse) {
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, cookies.clearSessionCookie().toString());
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<ApiEnvelope<UserResponse>> sessionResponse(
            AuthService.IssuedSession session, HttpServletResponse response, HttpStatus status) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookies.sessionCookie(session.sessionToken()).toString());
        return ResponseEntity.status(status).body(ApiEnvelope.ok(session.user()));
    }
}
