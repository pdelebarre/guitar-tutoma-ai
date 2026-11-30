package com.guitartutorial.security;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    private static final String SECRET = Base64.getEncoder().encodeToString(new byte[48]);

    @Test
    void refusesToStartWithoutASecret() {
        assertThatThrownBy(() -> new JwtTokenProvider("", 1000))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET is not set");
        assertThatThrownBy(() -> new JwtTokenProvider(null, 1000))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void refusesShortOrMalformedSecrets() {
        assertThatThrownBy(() -> new JwtTokenProvider(Base64.getEncoder().encodeToString(new byte[16]), 1000))
                .hasMessageContaining("at least 32 bytes");
        assertThatThrownBy(() -> new JwtTokenProvider("not base64 !!!", 1000))
                .hasMessageContaining("Base64");
    }

    @Test
    void roundTripsTheUserId() {
        JwtTokenProvider provider = new JwtTokenProvider(SECRET, 60_000);
        assertThat(provider.getUserIdFromToken(provider.generateToken(42L, "alice"))).isEqualTo(42L);
    }

    @Test
    void rejectsExpiredTamperedAndForeignTokens() {
        JwtTokenProvider provider = new JwtTokenProvider(SECRET, 60_000);
        JwtTokenProvider expired = new JwtTokenProvider(SECRET, -1000);
        byte[] otherKey = new byte[48];
        java.util.Arrays.fill(otherKey, (byte) 7);
        JwtTokenProvider other = new JwtTokenProvider(Base64.getEncoder().encodeToString(otherKey), 60_000);

        String token = provider.generateToken(1L, "a");
        assertThat(provider.getUserIdFromToken(expired.generateToken(1L, "a"))).isNull();
        assertThat(provider.getUserIdFromToken(other.generateToken(1L, "a"))).isNull();
        assertThat(provider.getUserIdFromToken(token.substring(0, token.length() - 2) + "xx")).isNull();
        assertThat(provider.getUserIdFromToken("garbage")).isNull();
    }
}
