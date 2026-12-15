package com.twinspace.dto;
import com.twinspace.domain.UserProfile.ProfileVisibility;
import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record UserProfileRequest(
    @NotNull @Past LocalDate dateOfBirth,
    @Size(max = 500) String bio,
    @Size(max = 500) String hobbies,
    @Size(max = 500) String interests,
    @NotNull ProfileVisibility visibility
) {}
