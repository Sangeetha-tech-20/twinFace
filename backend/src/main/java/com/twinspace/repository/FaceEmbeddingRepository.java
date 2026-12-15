package com.twinspace.repository;

import com.twinspace.domain.FaceEmbedding;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FaceEmbeddingRepository extends JpaRepository<FaceEmbedding, Long> {
    Optional<FaceEmbedding> findByUserIdAndActiveTrue(Long userId);
}
