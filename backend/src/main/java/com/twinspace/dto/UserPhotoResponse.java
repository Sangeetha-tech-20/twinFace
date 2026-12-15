package com.twinspace.dto;
import java.time.Instant;
public record UserPhotoResponse(Long id, String contentType, long fileSize, boolean active, Instant createdAt) {}
