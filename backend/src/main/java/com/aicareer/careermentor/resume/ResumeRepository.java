package com.aicareer.careermentor.resume;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResumeRepository extends JpaRepository<Resume, Long> {
    List<Resume> findByUserIdOrderByUploadedAtDesc(Long userId);
    long countByUserId(Long userId);

    @Query("SELECT COUNT(r) FROM Resume r WHERE LOWER(r.user.role) = LOWER(:role)")
    long countByUserRole(@Param("role") String role);
}
