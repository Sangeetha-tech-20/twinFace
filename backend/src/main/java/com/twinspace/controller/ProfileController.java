package com.twinspace.controller;

import com.twinspace.dto.*;
import com.twinspace.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.Arrays;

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

    @PostMapping(path = "/face-photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    @ResponseStatus(HttpStatus.CREATED)
    public UserPhotoResponse saveFacePhoto(@PathVariable Long userId,
                                           @RequestPart("file") MultipartFile file) {
        try {
            byte[] contents = file.getBytes();
            try {
                return users.addFacePhoto(userId, file.getContentType(), contents);
            } finally {
                Arrays.fill(contents, (byte) 0);
            }
        } catch (IOException exception) {
            throw new com.twinspace.exception.ValidationException("Unable to read the uploaded image.");
        }
    }

    @GetMapping("/face-photo")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public ResponseEntity<byte[]> getFacePhoto(@PathVariable Long userId) {
        UserService.FacePhotoContent photo = users.getFacePhoto(userId);
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(photo.contentType()))
            .header("X-Photo-Id", photo.id().toString())
            .header("X-Content-Type-Options", "nosniff")
            .cacheControl(CacheControl.noStore())
            .body(photo.contents());
    }

    @DeleteMapping("/face-photo/{photoId}")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFacePhoto(@PathVariable Long userId, @PathVariable Long photoId) {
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
