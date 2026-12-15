package com.twinspace.controller;

import com.twinspace.dto.*;
import com.twinspace.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users/{userId}")
public class ProfileController {
    private final UserService users;

    public ProfileController(UserService users) {
        this.users = users;
    }

    @PutMapping("/profile")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public UserProfileResponse saveProfile(@PathVariable Long userId,
                                           @Valid @RequestBody UserProfileRequest request) {
        return users.upsertProfile(userId, request);
    }

    @GetMapping("/profile")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public UserProfileResponse getProfile(@PathVariable Long userId) {
        return users.getProfile(userId);
    }

    @PostMapping("/photos")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    @ResponseStatus(HttpStatus.CREATED)
    public UserPhotoResponse registerPhoto(@PathVariable Long userId,
                                           @Valid @RequestBody PhotoRequest request) {
        return users.addPhoto(userId, request);
    }

    @DeleteMapping("/photos/{photoId}")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(@PathVariable Long userId, @PathVariable Long photoId) {
        users.deletePhoto(userId, photoId);
    }

    @PutMapping("/face-consent")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public FaceConsentResponse grantConsent(@PathVariable Long userId,
                                            @Valid @RequestBody FaceConsentRequest request) {
        return users.setConsent(userId, true, request.consentVersion());
    }

    @DeleteMapping("/face-consent")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public FaceConsentResponse withdrawConsent(@PathVariable Long userId,
                                               @Valid @RequestBody FaceConsentRequest request) {
        return users.setConsent(userId, false, request.consentVersion());
    }

    @GetMapping("/face-consent")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public FaceConsentResponse getConsent(@PathVariable Long userId) {
        return users.getConsent(userId);
    }
}
