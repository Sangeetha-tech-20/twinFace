package com.twinspace.repository;
import com.twinspace.domain.FaceConsent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface FaceConsentRepository extends JpaRepository<FaceConsent, Long> {
    Optional<FaceConsent> findTopByUserIdOrderByCreatedAtDescIdDesc(Long userId);
}
