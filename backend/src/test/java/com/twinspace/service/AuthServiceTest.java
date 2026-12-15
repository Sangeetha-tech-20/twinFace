package com.twinspace.service;

import com.twinspace.domain.User;
import com.twinspace.domain.UserProfile;
import com.twinspace.dto.AuthRequest;
import com.twinspace.dto.AuthResponse;
import com.twinspace.dto.RegisterRequest;
import com.twinspace.exception.UnauthorizedException;
import com.twinspace.repository.UserRepository;
import com.twinspace.repository.UserProfileRepository;
import com.twinspace.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    private UserRepository users;
    private UserProfileRepository profiles;
    private BCryptPasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        profiles = mock(UserProfileRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = mock(JwtService.class);
        when(jwtService.generateToken(any(User.class))).thenReturn("signed-token");
        when(jwtService.getExpirationMs()).thenReturn(3_600_000L);
        service = new AuthService(users, profiles, passwordEncoder, jwtService);
    }

    @Test
    void registerNormalizesEmailAndStoresOnlyPasswordHash() {
        when(users.existsByEmailIgnoreCase("person@example.com")).thenReturn(false);
        when(users.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(7L);
            return user;
        });

        AuthResponse response = service.register(
            new RegisterRequest(" Person@Example.com ", "password123", "Person", LocalDate.of(2000, 1, 1)));

        assertEquals("signed-token", response.accessToken());
        assertEquals("person@example.com", response.user().email());
        verify(users).save(argThat(user -> user.getPasswordHash() != null
            && passwordEncoder.matches("password123", user.getPasswordHash())
            && !user.getPasswordHash().equals("password123")));
        verify(profiles).save(argThat(profile -> profile.getUser().getId().equals(7L)
            && profile.getDateOfBirth().equals(LocalDate.of(2000, 1, 1))));
    }

    @Test
    void registerRejectsUsersUnder18() {
        when(users.existsByEmailIgnoreCase("minor@example.com")).thenReturn(false);

        assertThrows(com.twinspace.exception.ValidationException.class, () -> service.register(
            new RegisterRequest("minor@example.com", "password123", "Minor",
                LocalDate.now().minusYears(17))));
        verify(users, never()).save(any());
        verify(profiles, never()).save(any());
    }

    @Test
    void loginReturnsSameUnauthorizedErrorForUnknownEmailAndWrongPassword() {
        when(users.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());
        User user = new User();
        user.setId(3L);
        user.setEmail("person@example.com");
        user.setDisplayName("Person");
        user.setPasswordHash(passwordEncoder.encode("correct-password"));
        when(users.findByEmailIgnoreCase("person@example.com")).thenReturn(Optional.of(user));

        assertEquals("Invalid email or password.", assertThrows(UnauthorizedException.class,
            () -> service.login(new AuthRequest("missing@example.com", "password123"))).getMessage());
        assertEquals("Invalid email or password.", assertThrows(UnauthorizedException.class,
            () -> service.login(new AuthRequest("person@example.com", "wrong-password"))).getMessage());
    }

    @Test
    void loginReturnsTokenForActiveUserWithCorrectPassword() {
        User user = new User();
        user.setId(4L);
        user.setEmail("person@example.com");
        user.setDisplayName("Person");
        user.setPasswordHash(passwordEncoder.encode("correct-password"));
        when(users.findByEmailIgnoreCase("person@example.com")).thenReturn(Optional.of(user));

        AuthResponse response = service.login(new AuthRequest("person@example.com", "correct-password"));

        assertEquals("signed-token", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(3600, response.expiresInSeconds());
    }
}
