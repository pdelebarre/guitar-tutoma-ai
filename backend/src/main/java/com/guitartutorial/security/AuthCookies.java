package com.guitartutorial.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * The web app keeps its session in an httpOnly cookie, so scripts (and therefore XSS)
 * can never read the token. SameSite=Strict keeps the cookie off cross-site requests,
 * and {@link JwtAuthenticationFilter} additionally requires a custom header on unsafe
 * requests authenticated by the cookie.
 */
@Component
public class AuthCookies {

    private final String name;
    private final boolean secure;

    public AuthCookies(@Value("${app.auth-cookie.name:auth_token}") String name,
                       @Value("${app.auth-cookie.secure:false}") boolean secure) {
        this.name = name;
        this.secure = secure;
    }

    public ResponseCookie create(String token, Duration maxAge) {
        return base(token).maxAge(maxAge).build();
    }

    public ResponseCookie clear() {
        return base("").maxAge(Duration.ZERO).build();
    }

    public String read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path("/api");
    }
}
