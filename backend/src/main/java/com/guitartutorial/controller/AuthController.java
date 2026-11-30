package com.guitartutorial.controller;

import com.guitartutorial.dto.AuthResponse;
import com.guitartutorial.dto.LoginRequest;
import com.guitartutorial.dto.RegisterRequest;
import com.guitartutorial.dto.UserDto;
import com.guitartutorial.exception.UnauthorizedException;
import com.guitartutorial.security.AuthCookies;
import com.guitartutorial.security.CurrentUserId;
import com.guitartutorial.security.JwtTokenProvider;
import com.guitartutorial.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final AuthCookies authCookies;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthController(UserService userService, AuthCookies authCookies, JwtTokenProvider jwtTokenProvider) {
        this.userService = userService;
        this.authCookies = authCookies;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return withCookie(userService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return withCookie(userService.login(request));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, authCookies.clear().toString())
                .build();
    }

    @GetMapping("/me")
    public UserDto me(@CurrentUserId Long userId) {
        return userService.getUserById(userId)
                .orElseThrow(() -> new UnauthorizedException("User not found"));
    }

    private ResponseEntity<AuthResponse> withCookie(AuthResponse response) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE,
                        authCookies.create(response.token(), jwtTokenProvider.getExpiration()).toString())
                .body(response);
    }
}
