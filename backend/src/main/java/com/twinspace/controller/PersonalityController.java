package com.twinspace.controller;

import com.twinspace.dto.*;
import com.twinspace.service.PersonalityAndMatchService;
import com.twinspace.service.FaceMatchingService;
import com.twinspace.service.SimilarityService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class PersonalityController {
    private final PersonalityAndMatchService service;
    private final SimilarityService similarityService;
    private final FaceMatchingService faceMatchingService;

    public PersonalityController(PersonalityAndMatchService service, SimilarityService similarityService,
                                 FaceMatchingService faceMatchingService) {
        this.service = service;
        this.similarityService = similarityService;
        this.faceMatchingService = faceMatchingService;
    }

    @GetMapping("/personality/questions")
    public List<QuestionResponse> getQuestions() {
        return service.getQuestions();
    }

    @PostMapping("/personality/questions")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionResponse createQuestion(@Valid @RequestBody QuestionRequest request) {
        return service.createQuestion(request);
    }

    @GetMapping("/users/{userId}/personality/answers")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public List<PersonalityAnswerResponse> getAnswers(@PathVariable Long userId) {
        return service.getAnswers(userId);
    }

    @PutMapping("/users/{userId}/personality/answers")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public PersonalityAnswerResponse saveAnswer(@PathVariable Long userId,
                                                @Valid @RequestBody PersonalityAnswerRequest request) {
        return service.saveAnswer(userId, request);
    }

    @GetMapping("/users/{userId}/character-matches")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public java.util.List<CharacterMatchResponse> characterMatches(@PathVariable Long userId) {
        return similarityService.characterMatches(userId);
    }

    @PostMapping("/users/{userId}/character-matches")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public java.util.List<CharacterMatchResponse> calculateCharacterMatches(@PathVariable Long userId) {
        return similarityService.calculateCharacterMatches(userId);
    }

    @GetMapping("/users/{userId}/double-matches")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public java.util.List<DoubleMatchResponse> doubleMatches(@PathVariable Long userId) {
        return similarityService.doubleMatches(userId, faceMatchingService.findStoredFaceScores(userId));
    }

    @PostMapping("/users/{userId}/double-matches")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public java.util.List<DoubleMatchResponse> calculateDoubleMatches(@PathVariable Long userId) {
        return similarityService.calculateDoubleMatches(userId, faceMatchingService.findStoredFaceScores(userId));
    }
}
