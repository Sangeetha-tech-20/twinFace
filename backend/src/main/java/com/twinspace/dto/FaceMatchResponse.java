package com.twinspace.dto;

import java.math.BigDecimal;

public record FaceMatchResponse(Long matchedUserId, String displayName, BigDecimal similarityScore) {
}
