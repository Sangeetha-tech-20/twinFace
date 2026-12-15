package com.twinspace.dto;
import java.time.Instant;
public record SavedMatchResponse(Long id, MatchResultResponse match, Instant createdAt) {}
