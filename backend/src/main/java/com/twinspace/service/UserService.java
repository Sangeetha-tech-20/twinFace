package com.twinspace.service;

import com.twinspace.domain.*;
import com.twinspace.dto.*;
import com.twinspace.exception.ConflictException;
import com.twinspace.exception.ResourceNotFoundException;
import com.twinspace.exception.ValidationException;
import com.twinspace.repository.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class UserService {
    private final UserRepository users;
    private final UserProfileRepository profiles;
    private final UserPhotoRepository photos;
    private final FaceConsentRepository consents;
    private final FaceEmbeddingRepository embeddings;
    private final MatchResultRepository matchResults;
    private final SavedMatchRepository savedMatches;
    private final AuditLogRepository auditLogs;
    private final PasswordEncoder passwordEncoder;
    private final PrivatePhotoStorageService photoStorage;

    public UserService(UserRepository users, UserProfileRepository profiles, UserPhotoRepository photos,
                       FaceConsentRepository consents, FaceEmbeddingRepository embeddings,
                       MatchResultRepository matchResults, SavedMatchRepository savedMatches,
                       AuditLogRepository auditLogs,
                       PasswordEncoder passwordEncoder, PrivatePhotoStorageService photoStorage) {
        this.users = users;
        this.profiles = profiles;
        this.photos = photos;
        this.consents = consents;
        this.embeddings = embeddings;
        this.matchResults = matchResults;
        this.savedMatches = savedMatches;
        this.auditLogs = auditLogs;
        this.passwordEncoder = passwordEncoder;
        this.photoStorage = photoStorage;
    }

    @Transactional
    public UserResponse createUser(UserRequest request) {
        if (users.existsByEmailIgnoreCase(request.email())) {
            throw new ConflictException("A user with this email already exists.");
        }
        User user = new User();
        user.setEmail(request.email().trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setDisplayName(request.displayName().trim());
        user = users.save(user);
        audit(user, "USER_CREATED", "User", user.getId(), "User account created");
        return toUserResponse(user);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listUsers() {
        return users.findAll().stream().map(this::toUserResponse).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse getUser(Long id) {
        return toUserResponse(findUser(id));
    }

    @Transactional
    public UserProfileResponse upsertProfile(Long userId, UserProfileRequest request) {
        User user = findUser(userId);
        if (request.dateOfBirth().isAfter(LocalDate.now())
            || Period.between(request.dateOfBirth(), LocalDate.now()).getYears() < 18) {
            throw new ValidationException("The user must be 18 years or older.");
        }
        UserProfile profile = profiles.findByUserId(userId).orElseGet(UserProfile::new);
        profile.setUser(user);
        profile.setDateOfBirth(request.dateOfBirth());
        profile.setBio(request.bio());
        profile.setHobbies(request.hobbies());
        profile.setInterests(request.interests());
        profile.setVisibility(request.visibility());
        profile = profiles.save(profile);
        audit(user, "PROFILE_UPDATED", "UserProfile", profile.getId(), "Profile details updated");
        return toProfileResponse(profile);
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(Long userId) {
        UserProfile profile = profiles.findByUserId(userId)
            .orElseThrow(() -> new ResourceNotFoundException("Profile not found."));
        return toProfileResponse(profile);
    }

    @Transactional
    public UserPhotoResponse addPhoto(Long userId, PhotoRequest request) {
        User user = findUser(userId);
        UserPhoto photo = new UserPhoto();
        photo.setUser(user);
        photo.setPrivateStorageKey(request.privateStorageKey());
        photo.setContentType(request.contentType());
        photo.setFileSize(request.fileSize());
        photo = photos.save(photo);
        audit(user, "PHOTO_REGISTERED", "UserPhoto", photo.getId(), "Private photo registered");
        return toPhotoResponse(photo);
    }

    @Transactional
    public UserPhotoResponse addFacePhoto(Long userId, String contentType, byte[] contents) {
        User user = findUser(userId);
        requireCurrentFaceConsent(userId);
        validateFacePhoto(contentType, contents);
        if (findStoredFacePhoto(userId).isPresent()) {
            throw new ConflictException("Delete the saved face photo before uploading a replacement.");
        }

        String storageKey = photoStorage.store(contents);
        try {
            UserPhoto photo = new UserPhoto();
            photo.setUser(user);
            photo.setPrivateStorageKey(storageKey);
            photo.setContentType(contentType.toLowerCase(Locale.ROOT));
            photo.setFileSize(contents.length);
            photo = photos.save(photo);
            audit(user, "FACE_PHOTO_STORED", "UserPhoto", photo.getId(),
                "Encrypted face photo stored while current consent is active");
            return toPhotoResponse(photo);
        } catch (RuntimeException exception) {
            photoStorage.delete(storageKey);
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public FacePhotoContent getFacePhoto(Long userId) {
        requireCurrentFaceConsent(userId);
        UserPhoto photo = findStoredFacePhoto(userId)
            .orElseThrow(() -> new ResourceNotFoundException("No saved face photo was found."));
        return new FacePhotoContent(photo.getId(), photo.getContentType(),
            photoStorage.read(photo.getPrivateStorageKey()));
    }

    @Transactional
    public void deletePhoto(Long userId, Long photoId) {
        UserPhoto photo = photos.findById(photoId)
            .orElseThrow(() -> new ResourceNotFoundException("Photo not found."));
        if (!photo.getUser().getId().equals(userId)) {
            throw new ResourceNotFoundException("Photo not found.");
        }
        deleteStoredFile(photo);
        photo.setActive(false);
        photo.setDeletedAt(Instant.now());
        photo.setPrivateStorageKey("deleted");
        photos.save(photo);
        audit(photo.getUser(), "PHOTO_DELETED", "UserPhoto", photo.getId(), "Photo marked for deletion");
    }

    @Transactional
    public FaceConsentResponse setConsent(Long userId, boolean granted, String consentVersion) {
        if (!FaceConsent.CURRENT_VERSION.equals(consentVersion)) {
            throw new ValidationException("Please accept the current face photo storage consent.");
        }
        User user = users.findByIdForUpdate(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (!granted) {
            for (UserPhoto photo : photos.findByUserIdAndActiveTrue(userId)) {
                deleteStoredFile(photo);
                photo.setActive(false);
                photo.setDeletedAt(Instant.now());
                photo.setPrivateStorageKey("deleted");
                photos.save(photo);
            }
            List<MatchResult.MatchType> faceDerivedTypes = List.of(
                MatchResult.MatchType.FACE, MatchResult.MatchType.DOUBLE);
            savedMatches.deleteFaceDerivedForUser(userId, faceDerivedTypes);
            matchResults.deleteFaceDerivedForUser(userId, faceDerivedTypes);
            embeddings.findByUserIdAndActiveTrue(userId).ifPresent(embedding -> {
                embedding.setActive(false);
                embedding.setEncryptedVector(null);
                embedding.setVectorHash("DELETED");
                embedding.setPrivateStorageKey("deleted");
                embedding.setDeletedAt(Instant.now());
                embeddings.save(embedding);
            });
        }
        FaceConsent latest = consents.findTopByUserIdOrderByCreatedAtDescIdDesc(userId).orElse(null);
        if (latest != null && latest.isGranted() == granted
            && latest.getConsentVersion().equals(consentVersion)) {
            return toConsentResponse(latest);
        }

        FaceConsent consent = new FaceConsent();
        consent.setUser(user);
        consent.setGranted(granted);
        consent.setConsentVersion(consentVersion);
        Instant now = Instant.now();
        if (granted) {
            consent.setGrantedAt(now);
        } else {
            consent.setWithdrawnAt(now);
        }
        consent = consents.save(consent);
        audit(user, granted ? "FACE_CONSENT_GRANTED" : "FACE_CONSENT_WITHDRAWN",
            "FaceConsent", consent.getId(), "Face processing consent updated");
        return toConsentResponse(consent);
    }

    @Transactional(readOnly = true)
    public FaceConsentResponse getConsent(Long userId) {
        findUser(userId);
        return consents.findTopByUserIdOrderByCreatedAtDescIdDesc(userId)
            .map(consent -> new FaceConsentResponse(
                consent.getId(),
                consent.isGranted() && FaceConsent.CURRENT_VERSION.equals(consent.getConsentVersion()),
                consent.getConsentVersion(),
                consent.getGrantedAt(),
                consent.getWithdrawnAt()))
            .orElseGet(() -> new FaceConsentResponse(null, false, null, null, null));
    }

    private void requireCurrentFaceConsent(Long userId) {
        boolean granted = consents.findTopByUserIdOrderByCreatedAtDescIdDesc(userId)
            .map(consent -> consent.isGranted()
                && FaceConsent.CURRENT_VERSION.equals(consent.getConsentVersion()))
            .orElse(false);
        if (!granted) {
            throw new ValidationException("Current face photo storage consent is required.");
        }
    }

    private void validateFacePhoto(String contentType, byte[] contents) {
        Set<String> supportedTypes = Set.of("image/jpeg", "image/png", "image/webp");
        if (contentType == null || !supportedTypes.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new ValidationException("Supported image formats are JPEG, PNG and WebP.");
        }
        if (contents == null || contents.length == 0) {
            throw new ValidationException("An image file is required.");
        }
        if (contents.length > 10 * 1024 * 1024) {
            throw new ValidationException("Image exceeds the 10 MB limit.");
        }
    }

    private void deleteStoredFile(UserPhoto photo) {
        if (photoStorage.owns(photo.getPrivateStorageKey())) {
            photoStorage.delete(photo.getPrivateStorageKey());
        }
    }

    private java.util.Optional<UserPhoto> findStoredFacePhoto(Long userId) {
        return photos.findByUserIdAndActiveTrue(userId).stream()
            .filter(photo -> photoStorage.owns(photo.getPrivateStorageKey()))
            .max(Comparator.comparing((UserPhoto photo) -> photo.getCreatedAt())
                .thenComparing(photo -> photo.getId()));
    }

    private User findUser(Long id) {
        return users.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }

    private void audit(User actor, String action, String entityType, Long entityId, String details) {
        AuditLog log = new AuditLog();
        log.setActor(actor);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setDetails(details);
        auditLogs.save(log);
    }

    private UserResponse toUserResponse(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(),
            user.getRole().name(), user.getStatus().name(), user.getCreatedAt());
    }

    private UserProfileResponse toProfileResponse(UserProfile profile) {
        return new UserProfileResponse(profile.getId(), profile.getUser().getId(), profile.getDateOfBirth(),
            profile.getBio(), profile.getHobbies(), profile.getInterests(),
            profile.getVisibility().name(), profile.getCreatedAt());
    }

    private UserPhotoResponse toPhotoResponse(UserPhoto photo) {
        return new UserPhotoResponse(photo.getId(), photo.getContentType(), photo.getFileSize(),
            photo.isActive(), photo.getCreatedAt());
    }

    private FaceConsentResponse toConsentResponse(FaceConsent consent) {
        return new FaceConsentResponse(consent.getId(), consent.isGranted(), consent.getConsentVersion(),
            consent.getGrantedAt(), consent.getWithdrawnAt());
    }

    public record FacePhotoContent(Long id, String contentType, byte[] contents) {
    }
}
