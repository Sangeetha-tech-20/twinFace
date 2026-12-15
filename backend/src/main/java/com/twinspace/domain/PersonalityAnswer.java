package com.twinspace.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "personality_answers",
    uniqueConstraints = @UniqueConstraint(name = "uk_personality_answer", columnNames = {"user_id", "question_id"}))
public class PersonalityAnswer extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private PersonalityQuestion question;

    @Column(name = "selected_option", nullable = false, length = 100)
    private String selectedOption;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal score;

    @Column(name = "answered_at", nullable = false)
    private Instant answeredAt = Instant.now();

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public PersonalityQuestion getQuestion() { return question; }
    public void setQuestion(PersonalityQuestion question) { this.question = question; }
    public String getSelectedOption() { return selectedOption; }
    public void setSelectedOption(String selectedOption) { this.selectedOption = selectedOption; }
    public BigDecimal getScore() { return score; }
    public void setScore(BigDecimal score) { this.score = score; }
    public Instant getAnsweredAt() { return answeredAt; }
}
