package com.guitartutorial.service;

import com.guitartutorial.dto.AuthResponse;
import com.guitartutorial.dto.LoginRequest;
import com.guitartutorial.dto.RegisterRequest;
import com.guitartutorial.dto.UserDto;
import com.guitartutorial.entity.User;
import com.guitartutorial.exception.ConflictException;
import com.guitartutorial.exception.UnauthorizedException;
import com.guitartutorial.repository.UserRepository;
import com.guitartutorial.security.JwtTokenProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    /** Compared against when the username doesn't exist, so both paths take as long. */
    private final String dummyHash;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       JwtTokenProvider jwtTokenProvider) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsername(request.username())) {
            throw new ConflictException("Username already taken");
        }
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email already in use");
        }
        String displayName = request.displayName() != null && !request.displayName().isBlank()
                ? request.displayName().trim() : request.username();
        User user = userRepository.save(new User(request.username(), email,
                passwordEncoder.encode(request.password()), displayName));
        log.info("User registered: {}", user.getUsername());
        return authResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        Optional<User> user = userRepository.findByUsername(request.username());
        boolean matches = passwordEncoder.matches(request.password(),
                user.map(User::getPasswordHash).orElse(dummyHash));
        if (user.isEmpty() || !matches) {
            throw new UnauthorizedException("Invalid username or password");
        }
        return authResponse(user.get());
    }

    @Transactional(readOnly = true)
    public Optional<UserDto> getUserById(Long userId) {
        return userRepository.findById(userId)
                .map(u -> new UserDto(u.getId(), u.getUsername(), u.getEmail(), u.getDisplayName(), u.getCreatedAt()));
    }

    private AuthResponse authResponse(User user) {
        String token = jwtTokenProvider.generateToken(user.getId(), user.getUsername());
        return new AuthResponse(user.getId(), user.getUsername(), user.getDisplayName(), token);
    }
}
