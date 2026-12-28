package com.aicareer.careermentor.opportunity;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobOpportunityRepository extends JpaRepository<JobOpportunity, Long> {
    List<JobOpportunity> findByActiveTrue();
    long countByActiveTrue();
}
