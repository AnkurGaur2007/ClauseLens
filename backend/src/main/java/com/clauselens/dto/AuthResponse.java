package com.clauselens.dto;

/** Authentication result. Tokens travel in cookies, never in the response body. */
public record AuthResponse(UserResponse user) {
}
