package com.twinspace.repository;
import com.twinspace.domain.MatchResult;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Collection;
import java.util.Optional;

public interface MatchResultRepository extends JpaRepository<MatchResult, Long> {
    List<MatchResult> findByRequesterIdOrderByCreatedAtDesc(Long requesterId);
    long countByRequesterIdAndMatchType(Long requesterId, MatchResult.MatchType matchType);
    Optional<MatchResult> findFirstByRequesterIdAndMatchTypeOrderByOverallScoreDesc(
        Long requesterId, MatchResult.MatchType matchType);
    List<MatchResult> findTop3ByRequesterIdAndMatchTypeOrderByCreatedAtDesc(
        Long requesterId, MatchResult.MatchType matchType);

    @Modifying
    @Query("""
        delete from MatchResult match
        where match.matchType in :matchTypes
          and (match.requester.id = :userId or match.matchedUser.id = :userId)
        """)
    void deleteFaceDerivedForUser(@Param("userId") Long userId,
                                  @Param("matchTypes") Collection<MatchResult.MatchType> matchTypes);
}
