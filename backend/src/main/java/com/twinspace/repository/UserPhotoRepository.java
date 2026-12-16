package com.twinspace.repository;
import com.twinspace.domain.UserPhoto;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface UserPhotoRepository extends JpaRepository<UserPhoto, Long> {
    List<UserPhoto> findByUserIdAndActiveTrue(Long userId);
    java.util.Optional<UserPhoto> findTopByUserIdAndActiveTrueOrderByCreatedAtDescIdDesc(Long userId);
}
