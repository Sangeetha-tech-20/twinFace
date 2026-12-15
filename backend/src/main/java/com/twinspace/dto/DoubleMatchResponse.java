package com.twinspace.dto;

import java.math.BigDecimal;
import java.util.List;

public record DoubleMatchResponse(
    Long matchedUserId,
    String displayName,
    BigDecimal faceScore,
    BigDecimal characterScore,
    BigDecimal overallScore,
    List<String> sharedInterests
) {}
