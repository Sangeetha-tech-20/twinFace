package com.twinspace.dto;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
public record PersonalityAnswerRequest(
    @NotNull Long questionId,
    @NotBlank @Size(max = 100) String selectedOption,
    @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal score
) {}
