package com.twinspace.security;

import com.twinspace.domain.User;
import com.twinspace.repository.UserProfileRepository;
import com.twinspace.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityAuthorizationTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private UserProfileRepository profiles;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void rejectsRequestsWithoutBearerToken() throws Exception {
        mvc.perform(get("/api/users"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void registrationAndLoginIssueBearerTokens() throws Exception {
        mvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"new-user@example.com","password":"password123","displayName":"New User","dateOfBirth":"2000-01-01"}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.user.email").value("new-user@example.com"));
        User registered = users.findByEmailIgnoreCase("new-user@example.com").orElseThrow();
        org.junit.jupiter.api.Assertions.assertTrue(profiles.findByUserId(registered.getId()).isPresent());

        mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"new-user@example.com","password":"password123"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void rejectsInvalidBearerTokenAndInvalidCredentials() throws Exception {
        mvc.perform(get("/api/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
            .andExpect(status().isUnauthorized());

        MvcResult result = mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"missing@example.com","password":"password123"}
                    """))
            .andExpect(status().isUnauthorized())
            .andReturn();
        assertTrue(result.getResponse().getContentAsString().contains("Invalid email or password."));
    }

    @Test
    void allowsOwnerAndAdminButRejectsOtherUsersForUserResource() throws Exception {
        User owner = createUser("owner@example.com", User.UserRole.USER);
        User other = createUser("other@example.com", User.UserRole.USER);
        User admin = createUser("admin@example.com", User.UserRole.ADMIN);

        mvc.perform(get("/api/users/{id}", owner.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(owner)))
            .andExpect(status().isOk());

        mvc.perform(get("/api/users/{id}", owner.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(other)))
            .andExpect(status().isForbidden());

        mvc.perform(get("/api/users/{id}", owner.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk());

        mvc.perform(get("/api/users")
                .header(HttpHeaders.AUTHORIZATION, bearer(other)))
            .andExpect(status().isForbidden());

        mvc.perform(get("/api/users")
                .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk());
    }

    private User createUser(String email, User.UserRole role) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode("test-password"));
        user.setDisplayName(email.substring(0, email.indexOf('@')));
        user.setRole(role);
        return users.saveAndFlush(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user);
    }
}
