package com.twinspace.dto;
import jakarta.validation.constraints.*;
public record UserReportRequest(
    @NotNull Long reportedUserId,
    @NotBlank @Size(max = 50) String category,
    @NotBlank @Size(max = 1000) String description
) {}
