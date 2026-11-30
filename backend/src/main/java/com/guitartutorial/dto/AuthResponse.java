package com.guitartutorial.dto;

/**
 * Returned by login and register. The web app ignores {@code token} and relies on the
 * httpOnly cookie set in the same response; native clients send it as a Bearer token.
 */
public record AuthResponse(
        Long userId,
        String username,
        String displayName,
        String token
) {}
