package com.twinspace.controller;

import com.twinspace.domain.PersonalityQuestion;
import com.twinspace.domain.User;
import com.twinspace.repository.PersonalityQuestionRepository;
import com.twinspace.repository.PersonalityAnswerRepository;
import com.twinspace.repository.UserRepository;
import com.twinspace.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PersonalityProgressIntegrationTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PersonalityQuestionRepository questions;

    @Autowired
    private PersonalityAnswerRepository answers;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void answersCanBeLoadedAndUpdatedToResumeAQuiz() throws Exception {
        User user = createUser();
        PersonalityQuestion question = createQuestion();
        String authorization = "Bearer " + jwtService.generateToken(user);

        mvc.perform(put("/api/users/{id}/personality/answers", user.getId())
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content(answerRequest(question.getId(), "Option A", 50)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.selectedOption").value("Option A"));

        mvc.perform(put("/api/users/{id}/personality/answers", user.getId())
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content(answerRequest(question.getId(), "Option B", 100)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.selectedOption").value("Option B"));

        mvc.perform(get("/api/users/{id}/personality/answers", user.getId())
                .header(HttpHeaders.AUTHORIZATION, authorization))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].selectedOption").value("Option B"));

        assertEquals(1, answers.findByUserId(user.getId()).size());
    }

    private User createUser() {
        User user = new User();
        user.setEmail("personality-progress@example.test");
        user.setPasswordHash(passwordEncoder.encode("test-password"));
        user.setDisplayName("Quiz User");
        return users.saveAndFlush(user);
    }

    private PersonalityQuestion createQuestion() {
        PersonalityQuestion question = new PersonalityQuestion();
        question.setQuestionText("Choose one option.");
        question.setCategory("Values");
        question.setWeight(BigDecimal.ONE);
        question.setOptionsJson("[\"Option A\",\"Option B\"]");
        question.setPosition(999);
        return questions.saveAndFlush(question);
    }

    private String answerRequest(Long questionId, String selectedOption, int score) {
        return """
            {"questionId":%d,"selectedOption":"%s","score":%d}
            """.formatted(questionId, selectedOption, score);
    }
}
