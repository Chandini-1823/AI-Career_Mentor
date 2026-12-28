package com.aicareer.careermentor.resume;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumeAnalysisRepository extends JpaRepository<ResumeAnalysis,Long> {
    List<ResumeAnalysis> findByUserIdOrderByIdDesc(Long userId);
}
