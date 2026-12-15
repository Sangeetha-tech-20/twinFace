package com.twinspace.dto;
import jakarta.validation.constraints.*;

public record PhotoRequest(
    @NotBlank @Size(max = 500) String privateStorageKey,
    @NotBlank @Pattern(regexp = "image/(jpeg|png|webp)") String contentType,
    @PositiveOrZero @Max(10_485_760) long fileSize
) {}
