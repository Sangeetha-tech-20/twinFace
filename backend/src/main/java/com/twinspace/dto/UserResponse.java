package com.twinspace.dto;
import java.time.Instant;

public record UserResponse(Long id, String email, String displayName, String role, String status, Instant createdAt) {}
