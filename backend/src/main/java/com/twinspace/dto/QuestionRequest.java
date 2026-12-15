package com.twinspace.dto;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record QuestionRequest(
    @NotBlank @Size(max = 500) String questionText,
    @NotBlank @Size(max = 100) String category,
    @NotNull @DecimalMin("0.01") @DecimalMax("99.99") BigDecimal weight,
    @Size(max = 2000) String optionsJson,
    @Min(1) @Max(100) int position
) {}
