package com.aicareer.careermentor.roadmap;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoadmapRepository extends JpaRepository<CareerRoadmap, Long> {
    List<CareerRoadmap> findByStudentIdOrderByCreatedAtDesc(Long studentId);
    long countByStudentId(Long studentId);

    @Query("SELECT COUNT(c) FROM CareerRoadmap c WHERE LOWER(c.student.role) = LOWER(:role)")
    long countByStudentRole(@Param("role") String role);
}
