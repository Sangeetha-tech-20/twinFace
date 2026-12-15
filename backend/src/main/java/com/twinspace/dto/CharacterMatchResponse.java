package com.twinspace.dto;

import java.math.BigDecimal;
import java.util.List;

public record CharacterMatchResponse(
    Long matchedUserId,
    String displayName,
    BigDecimal characterScore,
    List<String> sharedInterests,
    List<String> sharedTraits,
    List<String> differentTraits
) {}
