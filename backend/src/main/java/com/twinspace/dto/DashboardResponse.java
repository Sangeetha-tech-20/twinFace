package com.twinspace.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record DashboardResponse(
    String displayName,
    String dateLabel,
    long faceMatchCount,
    long characterMatchCount,
    long doubleMatchCount,
    long savedMatchCount,
    int profileCompletionPercent,
    RecentMatch bestMatch,
    List<RecentMatch> recentMatches
) {
    public record RecentMatch(
        Long matchId,
        Long matchedUserId,
        String displayName,
        BigDecimal faceScore,
        BigDecimal characterScore,
        BigDecimal overallScore,
        Instant createdAt
    ) {}
}
