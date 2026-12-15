package com.twinspace.dto;
import java.math.BigDecimal;
public record QuestionResponse(Long id, String questionText, String category, BigDecimal weight, String optionsJson, int position) {}
