package com.twinspace.service;

import com.twinspace.domain.MatchResult;
import com.twinspace.domain.PersonalityQuestion;
import com.twinspace.domain.User;
import com.twinspace.domain.UserProfile;
import com.twinspace.dto.CharacterMatchResponse;
import com.twinspace.repository.MatchResultRepository;
import com.twinspace.repository.PersonalityAnswerRepository;
import com.twinspace.repository.PersonalityQuestionRepository;
import com.twinspace.repository.SavedMatchRepository;
import com.twinspace.repository.UserProfileRepository;
import com.twinspace.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

class DashboardServiceTest {
    @Test
    void returnsLiveCharacterMatchCountAndProfileCompletionFromStoredData() {
        User user = new User();
        user.setId(7L);
        user.setDisplayName("Dashboard User");
        User bestMatchUser = new User();
        bestMatchUser.setId(8L);
        bestMatchUser.setDisplayName("Best match");
        MatchResult bestMatch = new MatchResult();
        bestMatch.setId(20L);
        bestMatch.setMatchedUser(bestMatchUser);
        bestMatch.setOverallScore(new BigDecimal("95.00"));
        User recentMatchUser = new User();
        recentMatchUser.setId(9L);
        recentMatchUser.setDisplayName("Recent match");
        MatchResult recentMatch = new MatchResult();
        recentMatch.setId(21L);
        recentMatch.setMatchedUser(recentMatchUser);
        recentMatch.setOverallScore(new BigDecimal("48.00"));
        UserProfile profile = new UserProfile();
        profile.setUser(user);
        profile.setDateOfBirth(LocalDate.of(1999, 5, 1));
        profile.setBio("Bio");
        profile.setHobbies("Reading");
        profile.setInterests("Art");
        profile.setVisibility(UserProfile.ProfileVisibility.ELIGIBLE);

        UserRepository users = mock(UserRepository.class);
        UserProfileRepository profiles = mock(UserProfileRepository.class);
        PersonalityAnswerRepository answers = mock(PersonalityAnswerRepository.class);
        PersonalityQuestionRepository questions = mock(PersonalityQuestionRepository.class);
        MatchResultRepository matches = mock(MatchResultRepository.class);
        SavedMatchRepository saved = mock(SavedMatchRepository.class);
        SimilarityService similarity = mock(SimilarityService.class);
        when(users.findById(7L)).thenReturn(Optional.of(user));
        when(profiles.findByUserId(7L)).thenReturn(Optional.of(profile));
        when(answers.findByUserId(7L)).thenReturn(List.of());
        when(questions.findByActiveTrueOrderByPositionAsc()).thenReturn(List.of(
            new PersonalityQuestion(), new PersonalityQuestion()));
        when(matches.countByRequesterIdAndMatchType(7L, MatchResult.MatchType.FACE)).thenReturn(2L);
        when(matches.countByRequesterIdAndMatchType(7L, MatchResult.MatchType.CHARACTER)).thenReturn(3L);
        when(matches.countByRequesterIdAndMatchType(7L, MatchResult.MatchType.DOUBLE)).thenReturn(1L);
        when(similarity.characterMatches(7L)).thenReturn(List.of(
            new CharacterMatchResponse(11L, "Match one", BigDecimal.valueOf(90), List.of(), List.of(), List.of()),
            new CharacterMatchResponse(12L, "Match two", BigDecimal.valueOf(80), List.of(), List.of(), List.of()),
            new CharacterMatchResponse(13L, "Match three", BigDecimal.valueOf(70), List.of(), List.of(), List.of()),
            new CharacterMatchResponse(14L, "Match four", BigDecimal.valueOf(60), List.of(), List.of(), List.of())
        ));
        when(matches.findFirstByRequesterIdAndMatchTypeOrderByOverallScoreDesc(7L, MatchResult.MatchType.DOUBLE))
            .thenReturn(Optional.of(bestMatch));
        when(matches.findTop3ByRequesterIdAndMatchTypeOrderByCreatedAtDesc(7L, MatchResult.MatchType.DOUBLE))
            .thenReturn(List.of(recentMatch));
        when(saved.countByUserId(7L)).thenReturn(4L);

        var response = new DashboardService(users, profiles, answers, questions, matches, saved, similarity)
            .getDashboard(7L);

        assertEquals("Dashboard User", response.displayName());
        assertEquals(2L, response.faceMatchCount());
        assertEquals(4L, response.characterMatchCount());
        assertEquals(1L, response.doubleMatchCount());
        assertEquals(4L, response.savedMatchCount());
        assertEquals(50, response.profileCompletionPercent());
        assertEquals("Best match", response.bestMatch().displayName());
        assertEquals(20L, response.bestMatch().matchId());
        assertEquals("Recent match", response.recentMatches().get(0).displayName());
        assertEquals(21L, response.recentMatches().get(0).matchId());
    }
}
