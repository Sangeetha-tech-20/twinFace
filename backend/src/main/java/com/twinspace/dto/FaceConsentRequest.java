package com.twinspace.dto;
import jakarta.validation.constraints.NotBlank;
public record FaceConsentRequest(@NotBlank String consentVersion) {}
