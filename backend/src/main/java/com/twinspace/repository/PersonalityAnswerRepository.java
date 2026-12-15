package com.twinspace.repository;
import com.twinspace.domain.PersonalityAnswer;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface PersonalityAnswerRepository extends JpaRepository<PersonalityAnswer, Long> {
    List<PersonalityAnswer> findByUserId(Long userId);
    Optional<PersonalityAnswer> findByUserIdAndQuestionId(Long userId, Long questionId);
}
