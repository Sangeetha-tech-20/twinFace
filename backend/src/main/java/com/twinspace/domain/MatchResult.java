package com.twinspace.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "match_results")
public class MatchResult extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_id", nullable = false)
    private User requester;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "matched_user_id", nullable = false)
    private User matchedUser;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_type", nullable = false, length = 20)
    private MatchType matchType;

    @Column(name = "face_score", precision = 5, scale = 2)
    private BigDecimal faceScore;

    @Column(name = "character_score", precision = 5, scale = 2)
    private BigDecimal characterScore;

    @Column(name = "overall_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal overallScore;

    @Column(length = 1000)
    private String explanation;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public User getRequester() { return requester; }
    public void setRequester(User requester) { this.requester = requester; }
    public User getMatchedUser() { return matchedUser; }
    public void setMatchedUser(User matchedUser) { this.matchedUser = matchedUser; }
    public MatchType getMatchType() { return matchType; }
    public void setMatchType(MatchType matchType) { this.matchType = matchType; }
    public BigDecimal getFaceScore() { return faceScore; }
    public void setFaceScore(BigDecimal faceScore) { this.faceScore = faceScore; }
    public BigDecimal getCharacterScore() { return characterScore; }
    public void setCharacterScore(BigDecimal characterScore) { this.characterScore = characterScore; }
    public BigDecimal getOverallScore() { return overallScore; }
    public void setOverallScore(BigDecimal overallScore) { this.overallScore = overallScore; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public Instant getCreatedAt() { return createdAt; }

    public enum MatchType { FACE, CHARACTER, DOUBLE }
}
