package com.twinspace.dto;
import java.math.BigDecimal;
import java.time.Instant;
public record MatchResultResponse(
    Long id, Long requesterId, Long matchedUserId, String matchedUserDisplayName,
    String matchType, BigDecimal faceScore,
    BigDecimal characterScore, BigDecimal overallScore, String explanation, Instant createdAt
) {}
