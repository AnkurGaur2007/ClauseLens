package com.clauselens.service;

import com.clauselens.dto.LoginRequest;
import com.clauselens.dto.RegisterRequest;
import com.clauselens.dto.UserResponse;
import com.clauselens.entity.AppUser;
import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import com.clauselens.repository.AppUserRepository;
import com.clauselens.security.JwtTokenService;
import com.clauselens.security.LoginRateLimiter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
public class AuthService {

    /** A freshly issued session: the controller moves the token into the session cookie. */
    public record IssuedSession(UserResponse user, String sessionToken) {
    }

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService tokenService;
    private final LoginRateLimiter rateLimiter;
    private final String dummyHash;

    public AuthService(AppUserRepository users, PasswordEncoder passwordEncoder,
                       JwtTokenService tokenService, LoginRateLimiter rateLimiter) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.rateLimiter = rateLimiter;
        // Used to keep timing similar whether or not an email exists.
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public IssuedSession register(RegisterRequest request, String clientAddress) {
        rateLimiter.ensureAllowed("register|" + clientAddress);
        String email = normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_REGISTERED,
                    "An account with this email already exists. Try signing in instead.");
        }
        AppUser user = new AppUser(request.name().trim(), email, passwordEncoder.encode(request.password()));
        try {
            user = users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_REGISTERED,
                    "An account with this email already exists. Try signing in instead.");
        }
        return issue(user);
    }

    @Transactional
    public IssuedSession login(LoginRequest request, String clientAddress) {
        String email = normalizeEmail(request.email());
        String rateKey = "login|" + email + "|" + clientAddress;
        rateLimiter.ensureAllowed(rateKey);

        AppUser user = users.findByEmail(email).orElse(null);
        boolean matches = passwordEncoder.matches(request.password(),
                user == null ? dummyHash : user.getPasswordHash());
        if (user == null || !matches) {
            rateLimiter.recordFailure(rateKey);
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Email or password is incorrect.");
        }
        rateLimiter.reset(rateKey);
        return issue(user);
    }

    @Transactional(readOnly = true)
    public UserResponse requireUser(UUID userId) {
        return UserResponse.from(requireEntity(userId));
    }

    @Transactional(readOnly = true)
    public AppUser requireEntity(UUID userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_REQUIRED, "Sign in to continue."));
    }

    private IssuedSession issue(AppUser user) {
        return new IssuedSession(UserResponse.from(user), tokenService.issue(user));
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
