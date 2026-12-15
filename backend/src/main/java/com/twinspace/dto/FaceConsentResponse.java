package com.twinspace.dto;
import java.time.Instant;
public record FaceConsentResponse(Long id, boolean granted, String consentVersion, Instant grantedAt, Instant withdrawnAt) {}
