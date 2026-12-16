package com.twinspace.service;

import com.twinspace.domain.MatchResult;
import com.twinspace.domain.User;
import com.twinspace.domain.UserProfile;
import com.twinspace.dto.DashboardResponse;
import com.twinspace.exception.ResourceNotFoundException;
import com.twinspace.repository.MatchResultRepository;
import com.twinspace.repository.PersonalityAnswerRepository;
import com.twinspace.repository.PersonalityQuestionRepository;
import com.twinspace.repository.SavedMatchRepository;
import com.twinspace.repository.UserProfileRepository;
import com.twinspace.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Service
public class DashboardService {
    private static final DateTimeFormatter DATE_FORMAT =
        DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH);

    private final UserRepository users;
    private final UserProfileRepository profiles;
    private final PersonalityAnswerRepository answers;
    private final PersonalityQuestionRepository questions;
    private final MatchResultRepository matches;
    private final SavedMatchRepository savedMatches;
    private final SimilarityService similarity;

    public DashboardService(UserRepository users, UserProfileRepository profiles,
                            PersonalityAnswerRepository answers, PersonalityQuestionRepository questions,
                            MatchResultRepository matches, SavedMatchRepository savedMatches,
                            SimilarityService similarity) {
        this.users = users;
        this.profiles = profiles;
        this.answers = answers;
        this.questions = questions;
        this.matches = matches;
        this.savedMatches = savedMatches;
        this.similarity = similarity;
    }

    @Transactional(readOnly = true)
    public DashboardResponse getDashboard(Long userId) {
        User user = users.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        UserProfile profile = profiles.findByUserId(userId).orElse(null);
        DashboardResponse.RecentMatch bestMatch = matches
            .findFirstByRequesterIdAndMatchTypeOrderByOverallScoreDesc(userId, MatchResult.MatchType.DOUBLE)
            .map(this::toRecentMatch)
            .orElse(null);
        List<DashboardResponse.RecentMatch> recentMatches = matches
            .findTop3ByRequesterIdAndMatchTypeOrderByCreatedAtDesc(userId, MatchResult.MatchType.DOUBLE)
            .stream()
            .map(this::toRecentMatch)
            .toList();

        return new DashboardResponse(
            user.getDisplayName(),
            LocalDate.now().format(DATE_FORMAT),
            matches.countByRequesterIdAndMatchType(userId, MatchResult.MatchType.FACE),
            similarity.characterMatches(userId).size(),
            matches.countByRequesterIdAndMatchType(userId, MatchResult.MatchType.DOUBLE),
            savedMatches.countByUserId(userId),
            calculateCompletion(user, profile, answers.findByUserId(userId).size(),
                questions.findByActiveTrueOrderByPositionAsc().size()),
            bestMatch,
            recentMatches
        );
    }

    private DashboardResponse.RecentMatch toRecentMatch(MatchResult match) {
        return new DashboardResponse.RecentMatch(
            match.getId(),
            match.getMatchedUser().getId(),
            match.getMatchedUser().getDisplayName(),
            match.getFaceScore(),
            match.getCharacterScore(),
            match.getOverallScore(),
            match.getCreatedAt()
        );
    }

    private int calculateCompletion(User user, UserProfile profile, int answeredQuestions, int activeQuestions) {
        int completedProfileFields = 0;
        if (user.getDisplayName() != null && !user.getDisplayName().isBlank()) {
            completedProfileFields++;
        }
        if (profile != null) {
            if (profile.getDateOfBirth() != null) {
                completedProfileFields++;
            }
            if (profile.getBio() != null && !profile.getBio().isBlank()) {
                completedProfileFields++;
            }
            if (profile.getHobbies() != null && !profile.getHobbies().isBlank()) {
                completedProfileFields++;
            }
            if (profile.getInterests() != null && !profile.getInterests().isBlank()) {
                completedProfileFields++;
            }
        }
        double profileCompletion = completedProfileFields / 5.0;
        double quizCompletion = activeQuestions == 0
            ? 1.0
            : Math.min(1.0, answeredQuestions / (double) activeQuestions);
        return (int) Math.round((profileCompletion + quizCompletion) * 50);
    }
}
