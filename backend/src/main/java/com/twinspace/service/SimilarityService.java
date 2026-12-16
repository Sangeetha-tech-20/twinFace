package com.twinspace.service;

import com.twinspace.domain.PersonalityAnswer;
import com.twinspace.domain.User;
import com.twinspace.domain.UserProfile;
import com.twinspace.domain.MatchResult;
import com.twinspace.dto.CharacterMatchResponse;
import com.twinspace.dto.DoubleMatchResponse;
import com.twinspace.exception.ResourceNotFoundException;
import com.twinspace.repository.PersonalityAnswerRepository;
import com.twinspace.repository.MatchResultRepository;
import com.twinspace.repository.UserProfileRepository;
import com.twinspace.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class SimilarityService {
    private final UserRepository users;
    private final UserProfileRepository profiles;
    private final PersonalityAnswerRepository answers;
    private final MatchResultRepository matchResults;
    private final double faceWeight;
    private final double characterWeight;

    public SimilarityService(UserRepository users,
                             UserProfileRepository profiles,
                             PersonalityAnswerRepository answers,
                             MatchResultRepository matchResults,
                             @Value("${app.match.face-weight:0.40}") double faceWeight,
                             @Value("${app.match.character-weight:0.60}") double characterWeight) {
        this.users = users;
        this.profiles = profiles;
        this.answers = answers;
        this.matchResults = matchResults;
        this.faceWeight = faceWeight;
        this.characterWeight = characterWeight;
    }

    @Transactional(readOnly = true)
    public List<CharacterMatchResponse> characterMatches(Long requesterId) {
        findUser(requesterId);
        List<PersonalityAnswer> requesterAnswers = answers.findByUserId(requesterId);
        if (requesterAnswers.isEmpty()) {
            return List.of();
        }
        Map<Long, PersonalityAnswer> requesterByQuestion = requesterAnswers.stream()
            .collect(Collectors.toMap(answer -> answer.getQuestion().getId(), answer -> answer));

        List<CharacterMatchResponse> result = new ArrayList<>();
        for (User candidate : users.findAll()) {
            if (candidate.getId().equals(requesterId) || candidate.getStatus() != User.UserStatus.ACTIVE) {
                continue;
            }
            boolean eligibleForDiscovery = profiles.findByUserId(candidate.getId())
                .map(profile -> profile.getVisibility() == UserProfile.ProfileVisibility.ELIGIBLE)
                .orElse(false);
            if (!eligibleForDiscovery) {
                continue;
            }
            List<PersonalityAnswer> candidateAnswers = answers.findByUserId(candidate.getId());
            if (candidateAnswers.isEmpty()) {
                continue;
            }
            Map<Long, PersonalityAnswer> candidateByQuestion = candidateAnswers.stream()
                .collect(Collectors.toMap(answer -> answer.getQuestion().getId(), answer -> answer));
            double weightedTotal = 0;
            double weightTotal = 0;
            List<String> sharedTraits = new ArrayList<>();
            List<String> differentTraits = new ArrayList<>();
            for (Map.Entry<Long, PersonalityAnswer> entry : requesterByQuestion.entrySet()) {
                PersonalityAnswer candidateAnswer = candidateByQuestion.get(entry.getKey());
                if (candidateAnswer == null) {
                    continue;
                }
                double weight = entry.getValue().getQuestion().getWeight().doubleValue();
                boolean exactMatch = entry.getValue().getSelectedOption()
                    .equalsIgnoreCase(candidateAnswer.getSelectedOption());
                weightedTotal += exactMatch ? weight : 0;
                weightTotal += weight;
                if (exactMatch) {
                    sharedTraits.add(entry.getValue().getQuestion().getCategory());
                } else {
                    differentTraits.add(entry.getValue().getQuestion().getCategory());
                }
            }
            if (weightTotal == 0) {
                continue;
            }
            BigDecimal score = BigDecimal.valueOf(weightedTotal / weightTotal * 100)
                .setScale(2, RoundingMode.HALF_UP);
            result.add(new CharacterMatchResponse(
                candidate.getId(),
                candidate.getDisplayName(),
                score,
                sharedInterests(requesterId, candidate.getId()),
                sharedTraits.stream().distinct().sorted().toList(),
                differentTraits.stream().distinct().sorted().toList()
            ));
        }
        result.sort(Comparator.comparing(
            (CharacterMatchResponse match) -> match.characterScore()).reversed());
        return result;
    }

    @Transactional
    public List<CharacterMatchResponse> calculateCharacterMatches(Long requesterId) {
        User requester = findUser(requesterId);
        List<CharacterMatchResponse> result = characterMatches(requesterId);
        for (CharacterMatchResponse match : result) {
            User matchedUser = findUser(match.matchedUserId());
            MatchResult history = new MatchResult();
            history.setRequester(requester);
            history.setMatchedUser(matchedUser);
            history.setMatchType(MatchResult.MatchType.CHARACTER);
            history.setCharacterScore(match.characterScore());
            history.setOverallScore(match.characterScore());
            history.setExplanation("Weighted personality answer compatibility");
            matchResults.save(history);
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<DoubleMatchResponse> doubleMatches(Long requesterId, Map<Long, Double> faceScores) {
        findUser(requesterId);
        List<CharacterMatchResponse> characterMatches = characterMatches(requesterId);
        List<DoubleMatchResponse> result = new ArrayList<>();
        for (CharacterMatchResponse characterMatch : characterMatches) {
            BigDecimal faceScore = faceScores == null
                ? null
                : Optional.ofNullable(faceScores.get(characterMatch.matchedUserId()))
                    .map(value -> BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP))
                    .orElse(null);
            if (faceScore == null) {
                continue;
            }
            double overall = faceScore.doubleValue() * faceWeight
                + characterMatch.characterScore().doubleValue() * characterWeight;
            BigDecimal overallScore = BigDecimal.valueOf(overall).setScale(2, RoundingMode.HALF_UP);
            result.add(new DoubleMatchResponse(
                characterMatch.matchedUserId(),
                characterMatch.displayName(),
                faceScore,
                characterMatch.characterScore(),
                overallScore,
                characterMatch.sharedInterests()
            ));
        }
        result.sort(Comparator.comparing(
            (DoubleMatchResponse match) -> match.overallScore()).reversed());
        return result;
    }

    @Transactional
    public List<DoubleMatchResponse> calculateDoubleMatches(Long requesterId, Map<Long, Double> faceScores) {
        User requester = findUser(requesterId);
        List<DoubleMatchResponse> result = doubleMatches(requesterId, faceScores);
        for (DoubleMatchResponse match : result) {
            User matchedUser = findUser(match.matchedUserId());
            MatchResult history = new MatchResult();
            history.setRequester(requester);
            history.setMatchedUser(matchedUser);
            history.setMatchType(MatchResult.MatchType.DOUBLE);
            history.setFaceScore(match.faceScore());
            history.setCharacterScore(match.characterScore());
            history.setOverallScore(match.overallScore());
            history.setExplanation("Weighted face and character compatibility");
            matchResults.save(history);
        }
        return result;
    }

    private List<String> sharedInterests(Long firstId, Long secondId) {
        Optional<String> first = profiles.findByUserId(firstId).map(profile -> profile.getInterests());
        Optional<String> second = profiles.findByUserId(secondId).map(profile -> profile.getInterests());
        if (first.isEmpty() || second.isEmpty()) {
            return List.of();
        }
        Set<String> firstSet = Arrays.stream(first.get().split(","))
            .map(value -> value.trim()).filter(value -> !value.isEmpty())
            .map(value -> value.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        Set<String> secondSet = Arrays.stream(second.get().split(","))
            .map(value -> value.trim()).filter(value -> !value.isEmpty())
            .map(value -> value.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        firstSet.retainAll(secondSet);
        return firstSet.stream().distinct().sorted().toList();
    }

    private User findUser(Long id) {
        return users.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }
}
