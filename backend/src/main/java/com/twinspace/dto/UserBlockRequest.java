package com.twinspace.dto;
import jakarta.validation.constraints.NotNull; import jakarta.validation.constraints.Size;
public record UserBlockRequest(@NotNull Long blockedUserId, @Size(max = 500) String reason) {}
