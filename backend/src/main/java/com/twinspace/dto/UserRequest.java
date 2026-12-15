package com.twinspace.dto;

import jakarta.validation.constraints.*;

public record UserRequest(
    @NotBlank @Email @Size(max = 255) String email,
    @NotBlank @Size(min = 8, max = 100) String password,
    @NotBlank @Size(min = 2, max = 100) String displayName
) {}
