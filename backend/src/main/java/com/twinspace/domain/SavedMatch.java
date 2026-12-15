package com.twinspace.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "saved_matches",
    uniqueConstraints = @UniqueConstraint(name = "uk_saved_match", columnNames = {"user_id", "match_id"}))
public class SavedMatch extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private MatchResult match;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public MatchResult getMatch() { return match; }
    public void setMatch(MatchResult match) { this.match = match; }
    public Instant getCreatedAt() { return createdAt; }
}
