package com.twinspace.dto;
import com.twinspace.domain.MatchResult.MatchType;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
public record MatchResultRequest(
    @NotNull Long matchedUserId,
    @NotNull MatchType matchType,
    @DecimalMin("0") @DecimalMax("100") BigDecimal faceScore,
    @DecimalMin("0") @DecimalMax("100") BigDecimal characterScore,
    @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal overallScore,
    @Size(max = 1000) String explanation
) {}
