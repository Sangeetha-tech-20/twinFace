package com.twinspace.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "personality_questions")
public class PersonalityQuestion extends BaseEntity {
    @Column(name = "question_text", nullable = false, length = 500)
    private String questionText;

    @Column(nullable = false, length = 100)
    private String category;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal weight = BigDecimal.ONE;

    @Column(name = "options_json", columnDefinition = "json")
    private String optionsJson;

    @Column(nullable = false, unique = true)
    private int position;

    @Column(nullable = false)
    private boolean active = true;

    public String getQuestionText() { return questionText; }
    public void setQuestionText(String questionText) { this.questionText = questionText; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public BigDecimal getWeight() { return weight; }
    public void setWeight(BigDecimal weight) { this.weight = weight; }
    public String getOptionsJson() { return optionsJson; }
    public void setOptionsJson(String optionsJson) { this.optionsJson = optionsJson; }
    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = position; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
