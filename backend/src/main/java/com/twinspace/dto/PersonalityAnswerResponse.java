package com.twinspace.dto;
import java.math.BigDecimal;
import java.time.Instant;
public record PersonalityAnswerResponse(Long id, Long questionId, String selectedOption, BigDecimal score, Instant answeredAt) {}
