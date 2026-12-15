package com.twinspace.repository;
import com.twinspace.domain.SavedMatch;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface SavedMatchRepository extends JpaRepository<SavedMatch, Long> {
    List<SavedMatch> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<SavedMatch> findByUserIdAndMatchId(Long userId, Long matchId);
}
