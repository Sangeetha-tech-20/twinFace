package com.twinspace.repository;
import com.twinspace.domain.UserReport;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface UserReportRepository extends JpaRepository<UserReport, Long> {
    List<UserReport> findAllByOrderByCreatedAtDesc();
}
