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
import java.util.List;

@Service
public class UserService {
    private final UserRepository users;
    private final UserProfileRepository profiles;
    private final UserPhotoRepository photos;
    private final FaceConsentRepository consents;
    private final AuditLogRepository auditLogs;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository users, UserProfileRepository profiles, UserPhotoRepository photos,
                       FaceConsentRepository consents, AuditLogRepository auditLogs,
                       PasswordEncoder passwordEncoder) {
        this.users = users;
        this.profiles = profiles;
        this.photos = photos;
        this.consents = consents;
        this.auditLogs = auditLogs;
        this.passwordEncoder = passwordEncoder;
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
    public void deletePhoto(Long userId, Long photoId) {
        UserPhoto photo = photos.findById(photoId)
            .orElseThrow(() -> new ResourceNotFoundException("Photo not found."));
        if (!photo.getUser().getId().equals(userId)) {
            throw new ResourceNotFoundException("Photo not found.");
        }
        photo.setActive(false);
        photo.setDeletedAt(Instant.now());
        photos.save(photo);
        audit(photo.getUser(), "PHOTO_DELETED", "UserPhoto", photo.getId(), "Photo marked for deletion");
    }

    @Transactional
    public FaceConsentResponse setConsent(Long userId, boolean granted, String consentVersion) {
        User user = findUser(userId);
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
            .map(this::toConsentResponse)
            .orElseGet(() -> new FaceConsentResponse(null, false, null, null, null));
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
}
