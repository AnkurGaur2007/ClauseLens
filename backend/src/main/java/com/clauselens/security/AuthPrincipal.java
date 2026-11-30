package com.clauselens.security;

import java.util.UUID;

/** The authenticated user derived from the session JWT. */
public record AuthPrincipal(UUID userId, String email, String role) {
}
