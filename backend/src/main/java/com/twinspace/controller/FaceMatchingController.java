package com.twinspace.controller;

import com.twinspace.dto.FaceMatchResponse;
import com.twinspace.exception.ValidationException;
import com.twinspace.service.FaceMatchingService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/users/{userId}/face-matches")
public class FaceMatchingController {
    private final FaceMatchingService faceMatching;

    public FaceMatchingController(FaceMatchingService faceMatching) {
        this.faceMatching = faceMatching;
    }

    @Operation(summary = "Find consenting, discoverable face matches")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    @ResponseStatus(HttpStatus.OK)
    public List<FaceMatchResponse> findMatches(@PathVariable Long userId,
                                               @RequestPart("file") MultipartFile file) {
        try {
            byte[] image = file.getBytes();
            try {
                return faceMatching.findMatches(userId, file.getContentType(), image);
            } finally {
                java.util.Arrays.fill(image, (byte) 0);
            }
        } catch (IOException exception) {
            throw new ValidationException("Unable to read the uploaded image.");
        }
    }
}
