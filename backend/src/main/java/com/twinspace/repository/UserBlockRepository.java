package com.twinspace.repository;
import com.twinspace.domain.UserBlock;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface UserBlockRepository extends JpaRepository<UserBlock, Long> {
    List<UserBlock> findByBlockerIdOrderByCreatedAtDesc(Long blockerId);
    boolean existsByBlockerIdAndBlockedId(Long blockerId, Long blockedId);
}
