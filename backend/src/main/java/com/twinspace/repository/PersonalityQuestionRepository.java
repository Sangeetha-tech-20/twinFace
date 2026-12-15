package com.twinspace.repository;
import com.twinspace.domain.PersonalityQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface PersonalityQuestionRepository extends JpaRepository<PersonalityQuestion, Long> {
    List<PersonalityQuestion> findByActiveTrueOrderByPositionAsc();
}
