package com.twinspace.service;

import com.twinspace.domain.FaceEmbedding;
import com.twinspace.domain.FaceConsent;
import com.twinspace.domain.MatchResult;
import com.twinspace.domain.User;
import com.twinspace.domain.UserProfile;
import com.twinspace.dto.FaceMatchResponse;
import com.twinspace.exception.ResourceNotFoundException;
import com.twinspace.exception.ValidationException;
import com.twinspace.repository.FaceConsentRepository;
import com.twinspace.repository.FaceEmbeddingRepository;
import com.twinspace.repository.MatchResultRepository;
import com.twinspace.repository.UserBlockRepository;
import com.twinspace.repository.UserProfileRepository;
import com.twinspace.repository.UserRepository;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class FaceMatchingService {
    private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;
    private static final Set<String> SUPPORTED_TYPES = Set.of(
        MediaType.IMAGE_JPEG_VALUE, MediaType.IMAGE_PNG_VALUE, "image/webp");

    private final UserRepository users;
    private final UserProfileRepository profiles;
    private final FaceConsentRepository consents;
    private final FaceEmbeddingRepository embeddings;
    private final MatchResultRepository matchResults;
    private final UserBlockRepository blocks;
    private final AiFaceClient aiFaceClient;
    private final FaceEmbeddingCryptoService crypto;

    public FaceMatchingService(UserRepository users, UserProfileRepository profiles,
                               FaceConsentRepository consents, FaceEmbeddingRepository embeddings,
                               MatchResultRepository matchResults, UserBlockRepository blocks, AiFaceClient aiFaceClient,
                               FaceEmbeddingCryptoService crypto) {
        this.users = users;
        this.profiles = profiles;
        this.consents = consents;
        this.embeddings = embeddings;
        this.matchResults = matchResults;
        this.blocks = blocks;
        this.aiFaceClient = aiFaceClient;
        this.crypto = crypto;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<FaceMatchResponse> findMatches(Long requesterId, String contentType, byte[] image) {
        User requester = users.findById(requesterId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (requester.getStatus() != User.UserStatus.ACTIVE) {
            throw new ValidationException("This account cannot use face matching.");
        }
        if (!hasFaceConsent(requesterId)) {
            throw new ValidationException("Face matching consent is required before processing an image.");
        }
        validateImage(contentType, image);

        AiFaceClient.FaceEmbeddingData result = aiFaceClient.createEmbedding(image, contentType);
        float[] requesterVector = result.embedding();
        try {
            User lockedRequester = users.findByIdForUpdate(requesterId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
            if (lockedRequester.getStatus() != User.UserStatus.ACTIVE || !hasFaceConsent(requesterId)) {
                throw new ValidationException("Face matching consent is required before storing an embedding.");
            }
            saveEmbedding(lockedRequester, result);
            List<FaceMatchResponse> matches = new ArrayList<>();
            for (FaceEmbedding candidateEmbedding : embeddings.findAllByActiveTrue()) {
                User candidate = candidateEmbedding.getUser();
                Long candidateId = candidate.getId();
                if (!isEligibleFaceCandidate(requesterId, candidate)) {
                    continue;
                }
                byte[] encryptedVector = candidateEmbedding.getEncryptedVector();
                if (encryptedVector == null) {
                    throw new IllegalStateException("Active face embedding is missing its encrypted vector.");
                }
                float[] candidateVector = crypto.decrypt(encryptedVector);
                try {
                    double score = aiFaceClient.similarity(requesterVector, candidateVector);
                    BigDecimal faceScore = BigDecimal.valueOf(score).setScale(2, RoundingMode.HALF_UP);
                    matches.add(new FaceMatchResponse(candidateId, candidate.getDisplayName(), faceScore));
                    recordMatch(lockedRequester, candidate, faceScore, MatchResult.MatchType.FACE);
                } finally {
                    Arrays.fill(candidateVector, 0.0f);
                }
            }
            matches.sort(Comparator.comparing(
                (FaceMatchResponse match) -> match.similarityScore()).reversed());
            return matches;
        } finally {
            Arrays.fill(requesterVector, 0.0f);
        }
    }

    @Transactional(readOnly = true)
    public Map<Long, Double> findStoredFaceScores(Long requesterId) {
        User requester = users.findById(requesterId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (requester.getStatus() != User.UserStatus.ACTIVE || !hasFaceConsent(requesterId)) {
            return Map.of();
        }
        FaceEmbedding requesterEmbedding = embeddings.findByUserIdAndActiveTrue(requesterId).orElse(null);
        if (requesterEmbedding == null || requesterEmbedding.getEncryptedVector() == null) {
            return Map.of();
        }

        float[] requesterVector = crypto.decrypt(requesterEmbedding.getEncryptedVector());
        try {
            Map<Long, Double> scores = new HashMap<>();
            for (FaceEmbedding candidateEmbedding : embeddings.findAllByActiveTrue()) {
                User candidate = candidateEmbedding.getUser();
                if (!isEligibleFaceCandidate(requesterId, candidate)) {
                    continue;
                }
                byte[] encryptedVector = candidateEmbedding.getEncryptedVector();
                if (encryptedVector == null) {
                    throw new IllegalStateException("Active face embedding is missing its encrypted vector.");
                }
                float[] candidateVector = crypto.decrypt(encryptedVector);
                try {
                    scores.put(candidate.getId(), aiFaceClient.similarity(requesterVector, candidateVector));
                } finally {
                    Arrays.fill(candidateVector, 0.0f);
                }
            }
            return Map.copyOf(scores);
        } finally {
            Arrays.fill(requesterVector, 0.0f);
        }
    }

    private void saveEmbedding(User user, AiFaceClient.FaceEmbeddingData result) {
        FaceEmbedding embedding = embeddings.findByUserId(user.getId()).orElseGet(FaceEmbedding::new);
        embedding.setUser(user);
        embedding.setPrivateStorageKey("mysql:" + UUID.randomUUID());
        embedding.setModelName(result.modelName());
        embedding.setModelVersion(result.modelVersion());
        embedding.setVectorHash(crypto.hash(result.embedding()));
        embedding.setEncryptedVector(crypto.encrypt(result.embedding()));
        embedding.setActive(true);
        embedding.setDeletedAt(null);
        embeddings.save(embedding);
    }

    private boolean isEligibleFaceCandidate(Long requesterId, User candidate) {
        Long candidateId = candidate.getId();
        return !candidateId.equals(requesterId)
            && candidate.getStatus() == User.UserStatus.ACTIVE
            && !blocks.existsByBlockerIdAndBlockedId(requesterId, candidateId)
            && !blocks.existsByBlockerIdAndBlockedId(candidateId, requesterId)
            && isDiscoverable(candidateId)
            && hasFaceConsent(candidateId);
    }

    private void recordMatch(User requester, User candidate, BigDecimal score, MatchResult.MatchType matchType) {
        MatchResult history = new MatchResult();
        history.setRequester(requester);
        history.setMatchedUser(candidate);
        history.setMatchType(matchType);
        history.setFaceScore(score);
        history.setOverallScore(score);
        history.setExplanation("Face similarity score");
        matchResults.save(history);
    }

    private boolean hasFaceConsent(Long userId) {
        return consents.findTopByUserIdOrderByCreatedAtDescIdDesc(userId)
            .map(consent -> consent.isGranted()
                && FaceConsent.CURRENT_VERSION.equals(consent.getConsentVersion()))
            .orElse(false);
    }

    private boolean isDiscoverable(Long userId) {
        return profiles.findByUserId(userId)
            .map(profile -> profile.getVisibility() == UserProfile.ProfileVisibility.ELIGIBLE)
            .orElse(false);
    }

    private void validateImage(String contentType, byte[] image) {
        if (contentType == null || !SUPPORTED_TYPES.contains(contentType.toLowerCase())) {
            throw new ValidationException("Supported image formats are JPEG, PNG and WebP.");
        }
        if (image == null || image.length == 0) {
            throw new ValidationException("An image file is required.");
        }
        if (image.length > MAX_IMAGE_BYTES) {
            throw new ValidationException("Image exceeds the 10 MB limit.");
        }
    }
}
