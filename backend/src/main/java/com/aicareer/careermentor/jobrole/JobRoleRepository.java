package com.aicareer.careermentor.jobrole;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobRoleRepository extends JpaRepository<JobRole, Long> {
    List<JobRole> findByActiveTrue();
    long countByActiveTrue();
    boolean existsByNameIgnoreCase(String name);
}
