package com.twinspace.repository;
import com.twinspace.domain.MatchResult;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface MatchResultRepository extends JpaRepository<MatchResult, Long> {
    List<MatchResult> findByRequesterIdOrderByCreatedAtDesc(Long requesterId);
}
