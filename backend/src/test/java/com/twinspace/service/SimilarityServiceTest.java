package com.twinspace.service;

import com.twinspace.domain.PersonalityAnswer;
import com.twinspace.domain.PersonalityQuestion;
import com.twinspace.domain.User;
import com.twinspace.domain.UserProfile;
import com.twinspace.repository.PersonalityAnswerRepository;
import com.twinspace.repository.MatchResultRepository;
import com.twinspace.repository.UserProfileRepository;
import com.twinspace.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class SimilarityServiceTest {
    private UserRepository users;
    private UserProfileRepository profiles;
    private PersonalityAnswerRepository answers;
    private MatchResultRepository matchResults;
    private SimilarityService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        profiles = mock(UserProfileRepository.class);
        answers = mock(PersonalityAnswerRepository.class);
        matchResults = mock(MatchResultRepository.class);
        service = new SimilarityService(users, profiles, answers, matchResults, 0.4, 0.6);
    }

    @Test
    void characterMatchesOnlyIncludeUsersWhoOptedIntoEligibleDiscovery() {
        User requester = user(1L, "Requester");
        User eligible = user(2L, "Eligible");
        User privateUser = user(3L, "Private");
        User friendsOnly = user(4L, "Friends only");
        when(users.findById(1L)).thenReturn(Optional.of(requester));
        when(users.findAll()).thenReturn(List.of(requester, eligible, privateUser, friendsOnly));

        UserProfile eligibleProfile = profile(eligible, UserProfile.ProfileVisibility.ELIGIBLE);
        eligibleProfile.setInterests("art, music");
        when(profiles.findByUserId(eligible.getId())).thenReturn(Optional.of(eligibleProfile));
        when(profiles.findByUserId(privateUser.getId()))
            .thenReturn(Optional.of(profile(privateUser, UserProfile.ProfileVisibility.PRIVATE)));
        when(profiles.findByUserId(friendsOnly.getId()))
            .thenReturn(Optional.of(profile(friendsOnly, UserProfile.ProfileVisibility.FRIENDS)));
        UserProfile requesterProfile = profile(requester, UserProfile.ProfileVisibility.PRIVATE);
        requesterProfile.setInterests("Art, reading");
        when(profiles.findByUserId(requester.getId())).thenReturn(Optional.of(requesterProfile));

        PersonalityQuestion sharedQuestion = question(5L, "Values", BigDecimal.ONE);
        PersonalityQuestion differentQuestion = question(6L, "Lifestyle", BigDecimal.valueOf(2));
        when(answers.findByUserId(requester.getId())).thenReturn(List.of(
            answer(sharedQuestion, "Same choice"),
            answer(differentQuestion, "Indoor")
        ));
        when(answers.findByUserId(eligible.getId())).thenReturn(List.of(
            answer(sharedQuestion, "Same choice"),
            answer(differentQuestion, "Outdoor")
        ));

        var matches = service.characterMatches(requester.getId());

        assertEquals(1, matches.size());
        assertEquals(eligible.getId(), matches.getFirst().matchedUserId());
        assertEquals(new BigDecimal("33.33"), matches.getFirst().characterScore());
        assertEquals(List.of("Values"), matches.getFirst().sharedTraits());
        assertEquals(List.of("Lifestyle"), matches.getFirst().differentTraits());
        assertEquals(List.of("art"), matches.getFirst().sharedInterests());
        verify(answers, never()).findByUserId(privateUser.getId());
        verify(answers, never()).findByUserId(friendsOnly.getId());
    }

    @Test
    void doubleMatchesRequireFaceScoresAndPersistTheConfiguredWeightedResult() {
        User requester = user(1L, "Requester");
        User candidate = user(2L, "Candidate");
        when(users.findById(1L)).thenReturn(Optional.of(requester));
        when(users.findById(2L)).thenReturn(Optional.of(candidate));
        when(users.findAll()).thenReturn(List.of(requester, candidate));
        when(profiles.findByUserId(1L)).thenReturn(Optional.of(profile(requester,
            UserProfile.ProfileVisibility.PRIVATE)));
        when(profiles.findByUserId(2L)).thenReturn(Optional.of(profile(candidate,
            UserProfile.ProfileVisibility.ELIGIBLE)));
        PersonalityQuestion question = question(5L, "Values", BigDecimal.ONE);
        when(answers.findByUserId(1L)).thenReturn(List.of(answer(question, "Same choice")));
        when(answers.findByUserId(2L)).thenReturn(List.of(answer(question, "Same choice")));

        assertEquals(List.of(), service.doubleMatches(1L, java.util.Map.of()));

        var matches = service.calculateDoubleMatches(1L, java.util.Map.of(2L, 80.0));

        assertEquals(1, matches.size());
        assertEquals(new BigDecimal("80.00"), matches.getFirst().faceScore());
        assertEquals(new BigDecimal("100.00"), matches.getFirst().characterScore());
        assertEquals(new BigDecimal("92.00"), matches.getFirst().overallScore());
        verify(matchResults).save(argThat(history ->
            history.getMatchType() == com.twinspace.domain.MatchResult.MatchType.DOUBLE
                && history.getFaceScore().compareTo(new BigDecimal("80.00")) == 0
                && history.getOverallScore().compareTo(new BigDecimal("92.00")) == 0));
    }

    private User user(Long id, String displayName) {
        User user = new User();
        user.setId(id);
        user.setEmail(displayName.toLowerCase().replace(' ', '-') + "@example.test");
        user.setDisplayName(displayName);
        return user;
    }

    private UserProfile profile(User user, UserProfile.ProfileVisibility visibility) {
        UserProfile profile = new UserProfile();
        profile.setUser(user);
        profile.setDateOfBirth(LocalDate.of(2000, 1, 1));
        profile.setVisibility(visibility);
        return profile;
    }

    private PersonalityAnswer answer(PersonalityQuestion question, String selectedOption) {
        PersonalityAnswer answer = new PersonalityAnswer();
        answer.setQuestion(question);
        answer.setSelectedOption(selectedOption);
        answer.setScore(BigDecimal.ONE);
        return answer;
    }

    private PersonalityQuestion question(Long id, String category, BigDecimal weight) {
        PersonalityQuestion question = new PersonalityQuestion();
        question.setId(id);
        question.setCategory(category);
        question.setWeight(weight);
        return question;
    }
}
