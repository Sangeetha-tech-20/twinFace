package com.twinspace.controller;

import com.twinspace.dto.*;
import com.twinspace.service.PersonalityAndMatchService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users/{userId}")
public class MatchController {
    private final PersonalityAndMatchService service;

    public MatchController(PersonalityAndMatchService service) {
        this.service = service;
    }

    @PostMapping("/matches")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    @ResponseStatus(HttpStatus.CREATED)
    public MatchResultResponse createMatch(@PathVariable Long userId,
                                           @Valid @RequestBody MatchResultRequest request) {
        return service.createMatch(userId, request);
    }

    @GetMapping("/matches")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public List<MatchResultResponse> getMatches(@PathVariable Long userId) {
        return service.getMatches(userId);
    }

    @PostMapping("/saved-matches")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    @ResponseStatus(HttpStatus.CREATED)
    public SavedMatchResponse saveMatch(@PathVariable Long userId, @RequestParam Long matchId) {
        return service.saveMatch(userId, matchId);
    }

    @GetMapping("/saved-matches")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public List<SavedMatchResponse> getSavedMatches(@PathVariable Long userId) {
        return service.getSavedMatches(userId);
    }

    @DeleteMapping("/saved-matches/{savedMatchId}")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeSavedMatch(@PathVariable Long userId, @PathVariable Long savedMatchId) {
        service.removeSavedMatch(userId, savedMatchId);
    }
}
