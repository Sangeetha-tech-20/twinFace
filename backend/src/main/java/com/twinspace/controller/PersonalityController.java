package com.twinspace.controller;

import com.twinspace.dto.*;
import com.twinspace.service.PersonalityAndMatchService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class PersonalityController {
    private final PersonalityAndMatchService service;

    public PersonalityController(PersonalityAndMatchService service) {
        this.service = service;
    }

    @GetMapping("/personality/questions")
    public List<QuestionResponse> getQuestions() {
        return service.getQuestions();
    }

    @PostMapping("/personality/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionResponse createQuestion(@Valid @RequestBody QuestionRequest request) {
        return service.createQuestion(request);
    }

    @GetMapping("/users/{userId}/personality/answers")
    public List<PersonalityAnswerResponse> getAnswers(@PathVariable Long userId) {
        return service.getAnswers(userId);
    }

    @PutMapping("/users/{userId}/personality/answers")
    public PersonalityAnswerResponse saveAnswer(@PathVariable Long userId,
                                                @Valid @RequestBody PersonalityAnswerRequest request) {
        return service.saveAnswer(userId, request);
    }
}
