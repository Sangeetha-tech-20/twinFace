package com.twinspace.service;

import com.twinspace.domain.User;
import com.twinspace.domain.FaceEmbedding;
import com.twinspace.dto.UserRequest;
import com.twinspace.dto.UserResponse;
import com.twinspace.dto.UserProfileRequest;
import com.twinspace.domain.UserProfile;
import com.twinspace.exception.ConflictException;
import com.twinspace.exception.ValidationException;
import com.twinspace.repository.AuditLogRepository;
import com.twinspace.repository.FaceConsentRepository;
import com.twinspace.repository.FaceEmbeddingRepository;
import com.twinspace.repository.MatchResultRepository;
import com.twinspace.repository.SavedMatchRepository;
import com.twinspace.repository.UserPhotoRepository;
import com.twinspace.repository.UserProfileRepository;
import com.twinspace.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class UserServiceTest {
    private UserRepository users;
    private UserProfileRepository profiles;
    private UserPhotoRepository photos;
    private FaceConsentRepository consents;
    private FaceEmbeddingRepository embeddings;
    private MatchResultRepository matchResults;
    private SavedMatchRepository savedMatches;
    private AuditLogRepository auditLogs;
    private PrivatePhotoStorageService photoStorage;
    private UserService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        profiles = mock(UserProfileRepository.class);
        photos = mock(UserPhotoRepository.class);
        consents = mock(FaceConsentRepository.class);
        embeddings = mock(FaceEmbeddingRepository.class);
        matchResults = mock(MatchResultRepository.class);
        savedMatches = mock(SavedMatchRepository.class);
        auditLogs = mock(AuditLogRepository.class);
        photoStorage = mock(PrivatePhotoStorageService.class);
        service = new UserService(users, profiles, photos, consents, embeddings,
            matchResults, savedMatches, auditLogs, new BCryptPasswordEncoder(), photoStorage);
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

    @Test
    void profileRejectsUserUnder18() {
        User user = new User();
        user.setId(2L);
        user.setEmail("minor@example.com");
        when(users.findById(2L)).thenReturn(Optional.of(user));

        UserProfileRequest request = new UserProfileRequest(
            LocalDate.now().minusYears(17),
            "Minor profile",
            "Reading",
            "Games",
            UserProfile.ProfileVisibility.PRIVATE
        );

        assertThrows(ValidationException.class,
            () -> service.upsertProfile(2L, request));
        verify(profiles, never()).save(any());
    }

    @Test
    void withdrawingFaceConsentErasesStoredEmbeddingEvenWhenConsentWasAlreadyWithdrawn() {
        User user = new User();
        user.setId(7L);
        FaceEmbedding embedding = new FaceEmbedding();
        embedding.setActive(true);
        embedding.setEncryptedVector(new byte[] { 1, 2, 3 });
        com.twinspace.domain.FaceConsent previousConsent = new com.twinspace.domain.FaceConsent();
        previousConsent.setGranted(false);
        previousConsent.setConsentVersion("v1");
        when(users.findByIdForUpdate(7L)).thenReturn(Optional.of(user));
        when(consents.findTopByUserIdOrderByCreatedAtDescIdDesc(7L))
            .thenReturn(Optional.of(previousConsent));
        when(consents.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(embeddings.findByUserIdAndActiveTrue(7L)).thenReturn(Optional.of(embedding));

        service.setConsent(7L, false, "v2");

        verify(embeddings).save(argThat(saved ->
            !saved.isActive()
                && saved.getEncryptedVector() == null
                && "DELETED".equals(saved.getVectorHash())
                && "deleted".equals(saved.getPrivateStorageKey())
                && saved.getDeletedAt() != null));
        verify(savedMatches).deleteFaceDerivedForUser(7L,
            java.util.List.of(com.twinspace.domain.MatchResult.MatchType.FACE,
                com.twinspace.domain.MatchResult.MatchType.DOUBLE));
        verify(matchResults).deleteFaceDerivedForUser(7L,
            java.util.List.of(com.twinspace.domain.MatchResult.MatchType.FACE,
                com.twinspace.domain.MatchResult.MatchType.DOUBLE));
        verify(consents).save(argThat(saved -> "v2".equals(saved.getConsentVersion()) && !saved.isGranted()));
    }
}
