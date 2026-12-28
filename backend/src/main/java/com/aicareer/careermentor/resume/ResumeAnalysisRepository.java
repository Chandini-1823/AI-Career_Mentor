package com.aicareer.careermentor.resume;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResumeAnalysisRepository extends JpaRepository<ResumeAnalysis, Long> {
    List<ResumeAnalysis> findByUserIdOrderByIdDesc(Long userId);
    long countByUserId(Long userId);

    @Query("SELECT COUNT(a) FROM ResumeAnalysis a WHERE LOWER(a.user.role) = LOWER(:role)")
    long countByUserRole(@Param("role") String role);
}
