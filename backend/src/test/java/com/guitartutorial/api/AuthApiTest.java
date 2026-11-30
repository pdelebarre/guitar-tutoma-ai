package com.guitartutorial.api;

import com.guitartutorial.support.IntegrationTest;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthApiTest extends IntegrationTest {

    @Test
    void registerSetsHttpOnlyStrictCookieAndReturnsToken() throws Exception {
        String username = unique("alice");
        MvcResult result = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("username", username, "email", username + "@x.io",
                                "password", "long-enough-pw"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        String setCookie = result.getResponse().getHeader("Set-Cookie");
        assertThat(setCookie).startsWith("auth_token=").contains("HttpOnly").contains("SameSite=Strict")
                .contains("Path=/api");
    }

    @Test
    void registerRejectsShortPasswordAndDuplicateUsername() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("username", unique("bob"), "email", "b@x.io", "password", "short"))))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Password must be between 8 and 255 characters"))
                .andExpect(jsonPath("$.error").value("Password must be between 8 and 255 characters"));

        TestUser user = registerUser();
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("username", user.username(), "email", unique("c") + "@x.io",
                                "password", "long-enough-pw"))))
                .andExpect(status().isConflict());
    }

    @Test
    void loginWithWrongPasswordIs401() throws Exception {
        TestUser user = registerUser();
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("username", user.username(), "password", "wrong-password"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Invalid username or password"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("username", "nobody-" + unique("x"), "password", "whatever1"))))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("username", user.username(), "password", "correct-horse"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(user.id()));
    }

    @Test
    void meWorksWithBearerTokenOrCookie() throws Exception {
        TestUser user = registerUser();
        mvc.perform(user.auth(get("/api/auth/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(user.username()));
        mvc.perform(get("/api/auth/me").cookie(authCookie(user)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + user.token() + "x"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cookieOnUnsafeRequestRequiresCsrfHeader() throws Exception {
        TestUser user = registerUser();
        String body = toJson(Map.of("name", "Warm-ups"));
        mvc.perform(post("/api/playlists").cookie(authCookie(user))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/playlists").cookie(authCookie(user))
                        .header("X-Requested-With", "XMLHttpRequest")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
    }

    @Test
    void logoutClearsCookie() throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/logout").cookie(new Cookie("auth_token", "x")))
                .andExpect(status().isNoContent())
                .andReturn();
        assertThat(result.getResponse().getHeader("Set-Cookie")).contains("auth_token=").contains("Max-Age=0");
    }
}
