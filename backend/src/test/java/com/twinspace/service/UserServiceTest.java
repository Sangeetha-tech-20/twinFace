package com.twinspace.service;

import com.twinspace.domain.User;
import com.twinspace.dto.UserRequest;
import com.twinspace.dto.UserResponse;
import com.twinspace.exception.ConflictException;
import com.twinspace.repository.AuditLogRepository;
import com.twinspace.repository.FaceConsentRepository;
import com.twinspace.repository.UserPhotoRepository;
import com.twinspace.repository.UserProfileRepository;
import com.twinspace.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class UserServiceTest {
    private UserRepository users;
    private UserProfileRepository profiles;
    private UserPhotoRepository photos;
    private FaceConsentRepository consents;
    private AuditLogRepository auditLogs;
    private UserService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        profiles = mock(UserProfileRepository.class);
        photos = mock(UserPhotoRepository.class);
        consents = mock(FaceConsentRepository.class);
        auditLogs = mock(AuditLogRepository.class);
        service = new UserService(users, profiles, photos, consents, auditLogs, new BCryptPasswordEncoder());
    }

    @Test
    void createUserHashesPassword() {
        when(users.existsByEmailIgnoreCase("demo@example.com")).thenReturn(false);
        when(users.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(1L);
            return user;
        });

        UserResponse response = service.createUser(
            new UserRequest("demo@example.com", "password123", "Demo User"));

        assertEquals("demo@example.com", response.email());
        verify(users).save(argThat(user ->
            user.getPasswordHash() != null
                && !user.getPasswordHash().equals("password123")
                && user.getPasswordHash().startsWith("$2")));
        verify(auditLogs).save(any());
    }

    @Test
    void createUserRejectsDuplicateEmail() {
        when(users.existsByEmailIgnoreCase("demo@example.com")).thenReturn(true);

        assertThrows(ConflictException.class, () ->
            service.createUser(new UserRequest("demo@example.com", "password123", "Demo User")));
        verify(users, never()).save(any());
    }
}
