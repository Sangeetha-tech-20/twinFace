package com.twinspace.dto;
import java.time.Instant;
public record UserBlockResponse(Long id, Long blockedUserId, String reason, Instant createdAt) {}
