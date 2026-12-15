package com.twinspace.dto;
import java.time.Instant;
import java.time.LocalDate;

public record UserProfileResponse(
    Long id, Long userId, LocalDate dateOfBirth, String bio, String hobbies,
    String interests, String visibility, Instant createdAt
) {}
