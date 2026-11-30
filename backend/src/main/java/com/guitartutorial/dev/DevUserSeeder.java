package com.guitartutorial.dev;

import com.guitartutorial.entity.User;
import com.guitartutorial.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Development only: creates a test account at startup so the in-memory H2 database
 * always has a user to sign in with. Active only with the {@code local} profile
 * (docker-compose.dev.yml), never in production.
 */
@Component
@Profile("local")
public class DevUserSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevUserSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;

    public DevUserSeeder(UserRepository userRepository,
                         PasswordEncoder passwordEncoder,
                         @Value("${app.dev-user.username:tester}") String username,
                         @Value("${app.dev-user.password:password123}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (username.isBlank() || userRepository.existsByUsername(username)) {
            return;
        }
        userRepository.save(new User(username, username + "@example.com",
                passwordEncoder.encode(password), "Test User"));
        log.warn("Development profile: created test user '{}' (password '{}')", username, password);
    }
}
