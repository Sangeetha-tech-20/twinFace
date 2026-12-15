package com.twinspace.dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FaceConsentRequest(@NotBlank @Size(max = 30) String consentVersion) {}
