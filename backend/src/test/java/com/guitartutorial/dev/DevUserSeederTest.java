package com.guitartutorial.dev;

import com.guitartutorial.repository.UserRepository;
import com.guitartutorial.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DevUserSeederTest extends IntegrationTest {

    @Autowired
    ApplicationContext context;
    @Autowired
    UserRepository userRepository;
    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    void isNotActiveOutsideTheLocalProfile() {
        assertThat(context.getBeansOfType(DevUserSeeder.class)).isEmpty();
    }

    @Test
    void createsALoginOnceAndOnlyOnce() throws Exception {
        String username = unique("dev");
        DevUserSeeder seeder = new DevUserSeeder(userRepository, passwordEncoder, username, "password123");
        seeder.run(null);
        seeder.run(null);

        assertThat(userRepository.findAll().stream().filter(u -> u.getUsername().equals(username))).hasSize(1);
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"password123\"}"))
                .andExpect(status().isOk());
    }
}
