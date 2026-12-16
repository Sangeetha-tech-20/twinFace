package com.twinspace.repository;
import com.twinspace.domain.SavedMatch;
import com.twinspace.domain.MatchResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

public interface SavedMatchRepository extends JpaRepository<SavedMatch, Long> {
    List<SavedMatch> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<SavedMatch> findByUserIdAndMatchId(Long userId, Long matchId);
    long countByUserId(Long userId);

    @Modifying
    @Query("""
        delete from SavedMatch saved
        where saved.match.id in (
            select match.id from MatchResult match
            where match.matchType in :matchTypes
              and (match.requester.id = :userId or match.matchedUser.id = :userId)
        )
        """)
    void deleteFaceDerivedForUser(@Param("userId") Long userId,
                                  @Param("matchTypes") Collection<MatchResult.MatchType> matchTypes);
}
