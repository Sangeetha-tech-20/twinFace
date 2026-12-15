package com.twinspace.controller;

import com.twinspace.dto.*;
import com.twinspace.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users/{userId}")
public class ProfileController {
    private final UserService users;

    public ProfileController(UserService users) {
        this.users = users;
    }

    @PutMapping("/profile")
    public UserProfileResponse saveProfile(@PathVariable Long userId,
                                           @Valid @RequestBody UserProfileRequest request) {
        return users.upsertProfile(userId, request);
    }

    @GetMapping("/profile")
    public UserProfileResponse getProfile(@PathVariable Long userId) {
        return users.getProfile(userId);
    }

    @PostMapping("/photos")
    @ResponseStatus(HttpStatus.CREATED)
    public UserPhotoResponse registerPhoto(@PathVariable Long userId,
                                           @Valid @RequestBody PhotoRequest request) {
        return users.addPhoto(userId, request);
    }

    @DeleteMapping("/photos/{photoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(@PathVariable Long userId, @PathVariable Long photoId) {
        users.deletePhoto(userId, photoId);
    }

    @PutMapping("/face-consent")
    public FaceConsentResponse grantConsent(@PathVariable Long userId,
                                            @Valid @RequestBody FaceConsentRequest request) {
        return users.setConsent(userId, true, request.consentVersion());
    }

    @DeleteMapping("/face-consent")
    public FaceConsentResponse withdrawConsent(@PathVariable Long userId,
                                               @Valid @RequestBody FaceConsentRequest request) {
        return users.setConsent(userId, false, request.consentVersion());
    }

    @GetMapping("/face-consent")
    public FaceConsentResponse getConsent(@PathVariable Long userId) {
        return users.getConsent(userId);
    }
}
