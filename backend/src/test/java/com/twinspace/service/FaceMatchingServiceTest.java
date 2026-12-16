package com.twinspace.service;

import com.twinspace.domain.FaceConsent;
import com.twinspace.domain.FaceEmbedding;
import com.twinspace.domain.User;
import com.twinspace.domain.UserProfile;
import com.twinspace.dto.FaceMatchResponse;
import com.twinspace.exception.ValidationException;
import com.twinspace.repository.FaceConsentRepository;
import com.twinspace.repository.FaceEmbeddingRepository;
import com.twinspace.repository.MatchResultRepository;
import com.twinspace.repository.UserBlockRepository;
import com.twinspace.repository.UserProfileRepository;
import com.twinspace.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FaceMatchingServiceTest {
    private final FaceEmbeddingCryptoService crypto = new FaceEmbeddingCryptoService(
        java.util.Base64.getEncoder().encodeToString(new byte[32]));
    private UserRepository users;
    private UserProfileRepository profiles;
    private FaceConsentRepository consents;
    private FaceEmbeddingRepository embeddings;
    private MatchResultRepository matchResults;
    private UserBlockRepository blocks;
    private AiFaceClient aiFaceClient;
    private FaceMatchingService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        profiles = mock(UserProfileRepository.class);
        consents = mock(FaceConsentRepository.class);
        embeddings = mock(FaceEmbeddingRepository.class);
        matchResults = mock(MatchResultRepository.class);
        blocks = mock(UserBlockRepository.class);
        aiFaceClient = mock(AiFaceClient.class);
        service = new FaceMatchingService(users, profiles, consents, embeddings, matchResults,
            blocks, aiFaceClient, crypto);
    }

    @Test
    void requiresPersistedConsentBeforeCallingFaceService() {
        User requester = user(1L, "Requester");
        when(users.findById(1L)).thenReturn(Optional.of(requester));
        when(consents.findTopByUserIdOrderByCreatedAtDescIdDesc(1L)).thenReturn(Optional.empty());

        assertThrows(ValidationException.class,
            () -> service.findMatches(1L, "image/png", new byte[] { 1 }));

        verifyNoInteractions(aiFaceClient);
        verify(embeddings, never()).save(any());
    }

    @Test
    void doesNotPersistEmbeddingWhenConsentIsWithdrawnDuringProcessing() {
        User requester = user(1L, "Requester");
        when(users.findById(1L)).thenReturn(Optional.of(requester));
        AtomicInteger consentChecks = new AtomicInteger();
        when(consents.findTopByUserIdOrderByCreatedAtDescIdDesc(1L))
            .thenAnswer(invocation -> consentChecks.getAndIncrement() == 0
                ? Optional.of(consent(requester))
                : Optional.empty());
        when(aiFaceClient.createEmbedding(any(), eq("image/png")))
            .thenReturn(new AiFaceClient.FaceEmbeddingData("SFace", "2021dec", new float[] { 1.0f, 0.0f }));
        when(users.findByIdForUpdate(1L)).thenReturn(Optional.of(requester));

        assertThrows(ValidationException.class,
            () -> service.findMatches(1L, "image/png", new byte[] { 1 }));

        verify(embeddings, never()).save(any());
    }

    @Test
    void storesEncryptedVectorAndReturnsOnlyConsentingEligibleMatches() {
        User requester = user(1L, "Requester");
        User candidate = user(2L, "Candidate");
        FaceEmbedding candidateEmbedding = new FaceEmbedding();
        candidateEmbedding.setUser(candidate);
        candidateEmbedding.setActive(true);
        candidateEmbedding.setEncryptedVector(crypto.encrypt(new float[] { 1.0f, 0.0f }));

        when(users.findById(1L)).thenReturn(Optional.of(requester));
        when(consents.findTopByUserIdOrderByCreatedAtDescIdDesc(1L))
            .thenReturn(Optional.of(consent(requester)));
        when(aiFaceClient.createEmbedding(any(), eq("image/png")))
            .thenReturn(new AiFaceClient.FaceEmbeddingData("SFace", "2021dec", new float[] { 1.0f, 0.0f }));
        when(users.findByIdForUpdate(1L)).thenReturn(Optional.of(requester));
        when(embeddings.findByUserId(1L)).thenReturn(Optional.empty());
        when(embeddings.save(any(FaceEmbedding.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(embeddings.findAllByActiveTrue()).thenReturn(List.of(candidateEmbedding));
        when(users.findById(2L)).thenReturn(Optional.of(candidate));
        when(profiles.findByUserId(2L))
            .thenReturn(Optional.of(profile(candidate, UserProfile.ProfileVisibility.ELIGIBLE)));
        when(consents.findTopByUserIdOrderByCreatedAtDescIdDesc(2L))
            .thenReturn(Optional.of(consent(candidate)));
        when(aiFaceClient.similarity(any(), any())).thenReturn(98.5);

        List<FaceMatchResponse> matches = service.findMatches(1L, "image/png", new byte[] { 3, 4 });

        assertEquals(1, matches.size());
        assertEquals(2L, matches.getFirst().matchedUserId());
        assertEquals("Candidate", matches.getFirst().displayName());
        assertEquals(98.5, matches.getFirst().similarityScore().doubleValue());
        verify(embeddings).save(argThat(saved ->
            saved.isActive()
                && saved.getEncryptedVector() != null
                && !java.util.Arrays.equals(
                    java.nio.ByteBuffer.allocate(8).putFloat(1.0f).putFloat(0.0f).array(),
                    saved.getEncryptedVector())));
        assertFalse(matches.getFirst().toString().contains("embedding"));
    }

    private User user(Long id, String displayName) {
        User user = new User();
        user.setId(id);
        user.setDisplayName(displayName);
        return user;
    }

    private FaceConsent consent(User user) {
        FaceConsent consent = new FaceConsent();
        consent.setUser(user);
        consent.setGranted(true);
        consent.setConsentVersion("v2");
        return consent;
    }

    private UserProfile profile(User user, UserProfile.ProfileVisibility visibility) {
        UserProfile profile = new UserProfile();
        profile.setUser(user);
        profile.setVisibility(visibility);
        return profile;
    }
}
