package com.twinspace.service;

import com.twinspace.domain.*;
import com.twinspace.dto.*;
import com.twinspace.exception.ResourceNotFoundException;
import com.twinspace.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PersonalityAndMatchService {
    private final PersonalityQuestionRepository questions;
    private final PersonalityAnswerRepository answers;
    private final MatchResultRepository matches;
    private final SavedMatchRepository savedMatches;
    private final UserBlockRepository blocks;
    private final UserReportRepository reports;
    private final AuditLogRepository auditLogs;
    private final UserRepository users;

    public PersonalityAndMatchService(PersonalityQuestionRepository questions,
                                      PersonalityAnswerRepository answers,
                                      MatchResultRepository matches,
                                      SavedMatchRepository savedMatches,
                                      UserBlockRepository blocks,
                                      UserReportRepository reports,
                                      AuditLogRepository auditLogs,
                                      UserRepository users) {
        this.questions = questions;
        this.answers = answers;
        this.matches = matches;
        this.savedMatches = savedMatches;
        this.blocks = blocks;
        this.reports = reports;
        this.auditLogs = auditLogs;
        this.users = users;
    }

    @Transactional
    public QuestionResponse createQuestion(QuestionRequest request) {
        PersonalityQuestion question = new PersonalityQuestion();
        question.setQuestionText(request.questionText());
        question.setCategory(request.category());
        question.setWeight(request.weight());
        question.setOptionsJson(request.optionsJson());
        question.setPosition(request.position());
        question = questions.save(question);
        return toQuestion(question);
    }

    @Transactional(readOnly = true)
    public List<QuestionResponse> getQuestions() {
        return questions.findByActiveTrueOrderByPositionAsc().stream().map(this::toQuestion).toList();
    }

    @Transactional
    public PersonalityAnswerResponse saveAnswer(Long userId, PersonalityAnswerRequest request) {
        User user = findUser(userId);
        PersonalityQuestion question = questions.findById(request.questionId())
            .orElseThrow(() -> new ResourceNotFoundException("Personality question not found."));
        PersonalityAnswer answer = answers.findByUserIdAndQuestionId(userId, question.getId())
            .orElseGet(PersonalityAnswer::new);
        answer.setUser(user);
        answer.setQuestion(question);
        answer.setSelectedOption(request.selectedOption());
        answer.setScore(request.score());
        answer = answers.save(answer);
        return new PersonalityAnswerResponse(answer.getId(), question.getId(), answer.getSelectedOption(),
            answer.getScore(), answer.getAnsweredAt());
    }

    @Transactional(readOnly = true)
    public List<PersonalityAnswerResponse> getAnswers(Long userId) {
        return answers.findByUserId(userId).stream()
            .map(answer -> new PersonalityAnswerResponse(answer.getId(), answer.getQuestion().getId(),
                answer.getSelectedOption(), answer.getScore(), answer.getAnsweredAt()))
            .toList();
    }

    @Transactional
    public MatchResultResponse createMatch(Long requesterId, MatchResultRequest request) {
        User requester = findUser(requesterId);
        User matchedUser = findUser(request.matchedUserId());
        if (requester.getId().equals(matchedUser.getId())) {
            throw new com.twinspace.exception.ValidationException("A user cannot create a match with themselves.");
        }
        MatchResult match = new MatchResult();
        match.setRequester(requester);
        match.setMatchedUser(matchedUser);
        match.setMatchType(request.matchType());
        match.setFaceScore(request.faceScore());
        match.setCharacterScore(request.characterScore());
        match.setOverallScore(request.overallScore());
        match.setExplanation(request.explanation());
        match = matches.save(match);
        audit(requester, "MATCH_CREATED", "MatchResult", match.getId(), "Match result stored");
        return toMatch(match);
    }

    @Transactional(readOnly = true)
    public List<MatchResultResponse> getMatches(Long requesterId) {
        findUser(requesterId);
        return matches.findByRequesterIdOrderByCreatedAtDesc(requesterId).stream().map(this::toMatch).toList();
    }

    @Transactional
    public SavedMatchResponse saveMatch(Long userId, Long matchId) {
        User user = findUser(userId);
        MatchResult match = matches.findById(matchId)
            .orElseThrow(() -> new ResourceNotFoundException("Match result not found."));
        if (!match.getRequester().getId().equals(userId)) {
            throw new ResourceNotFoundException("Match result not found.");
        }
        SavedMatch saved = savedMatches.findByUserIdAndMatchId(userId, matchId).orElseGet(SavedMatch::new);
        saved.setUser(user);
        saved.setMatch(match);
        saved = savedMatches.save(saved);
        audit(user, "MATCH_SAVED", "SavedMatch", saved.getId(), "Match saved");
        return new SavedMatchResponse(saved.getId(), toMatch(match), saved.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public List<SavedMatchResponse> getSavedMatches(Long userId) {
        findUser(userId);
        return savedMatches.findByUserIdOrderByCreatedAtDesc(userId).stream()
            .map(saved -> new SavedMatchResponse(saved.getId(), toMatch(saved.getMatch()), saved.getCreatedAt()))
            .toList();
    }

    @Transactional
    public void removeSavedMatch(Long userId, Long savedMatchId) {
        SavedMatch saved = savedMatches.findById(savedMatchId)
            .orElseThrow(() -> new ResourceNotFoundException("Saved match not found."));
        if (!saved.getUser().getId().equals(userId)) {
            throw new ResourceNotFoundException("Saved match not found.");
        }
        savedMatches.delete(saved);
        audit(saved.getUser(), "MATCH_UNSAVED", "SavedMatch", savedMatchId, "Match removed from saved matches");
    }

    @Transactional
    public void blockUser(Long blockerId, UserBlockRequest request) {
        User blocker = findUser(blockerId);
        User blocked = findUser(request.blockedUserId());
        if (blocker.getId().equals(blocked.getId())) {
            throw new com.twinspace.exception.ValidationException("A user cannot block themselves.");
        }
        UserBlock block = new UserBlock();
        block.setBlocker(blocker);
        block.setBlocked(blocked);
        block.setReason(request.reason());
        blocks.save(block);
        audit(blocker, "USER_BLOCKED", "UserBlock", block.getId(), "User blocked");
    }

    @Transactional(readOnly = true)
    public List<UserBlockResponse> getBlocks(Long blockerId) {
        return blocks.findByBlockerIdOrderByCreatedAtDesc(blockerId).stream()
            .map(block -> new UserBlockResponse(block.getId(), block.getBlocked().getId(),
                block.getReason(), block.getCreatedAt()))
            .toList();
    }

    @Transactional
    public void reportUser(Long reporterId, UserReportRequest request) {
        User reporter = findUser(reporterId);
        User reported = findUser(request.reportedUserId());
        if (reporter.getId().equals(reported.getId())) {
            throw new com.twinspace.exception.ValidationException("A user cannot report themselves.");
        }
        UserReport report = new UserReport();
        report.setReporter(reporter);
        report.setReported(reported);
        report.setCategory(request.category());
        report.setDescription(request.description());
        reports.save(report);
        audit(reporter, "USER_REPORTED", "UserReport", report.getId(), "User report submitted");
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> getAuditLogs(Long actorId) {
        return auditLogs.findByActorIdOrderByCreatedAtDesc(actorId).stream()
            .map(log -> new AuditLogResponse(log.getId(), log.getActor() == null ? null : log.getActor().getId(),
                log.getAction(), log.getEntityType(), log.getEntityId(), log.getDetails(), log.getCreatedAt()))
            .toList();
    }

    private User findUser(Long id) {
        return users.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }

    private void audit(User actor, String action, String entityType, Long entityId, String details) {
        AuditLog log = new AuditLog();
        log.setActor(actor);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setDetails(details);
        auditLogs.save(log);
    }

    private QuestionResponse toQuestion(PersonalityQuestion question) {
        return new QuestionResponse(question.getId(), question.getQuestionText(), question.getCategory(),
            question.getWeight(), question.getOptionsJson(), question.getPosition());
    }

    private MatchResultResponse toMatch(MatchResult match) {
        return new MatchResultResponse(match.getId(), match.getRequester().getId(), match.getMatchedUser().getId(),
            match.getMatchedUser().getDisplayName(), match.getMatchType().name(), match.getFaceScore(), match.getCharacterScore(),
            match.getOverallScore(), match.getExplanation(), match.getCreatedAt());
    }
}
