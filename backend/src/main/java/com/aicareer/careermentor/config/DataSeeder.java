package com.aicareer.careermentor.config;

import com.aicareer.careermentor.jobrole.JobRole;
import com.aicareer.careermentor.jobrole.JobRoleRepository;
import com.aicareer.careermentor.opportunity.JobOpportunity;
import com.aicareer.careermentor.opportunity.JobOpportunityRepository;
import com.aicareer.careermentor.user.User;
import com.aicareer.careermentor.user.UserRepository;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataSeeder {

    @Bean
    CommandLineRunner seedRoles(
            JobRoleRepository roles,
            JobOpportunityRepository opportunities,
            UserRepository users,
            PasswordEncoder encoder,
            @Value("${app.initial-admin-email:}") String adminEmail,
            @Value("${app.initial-admin-password:}") String adminPassword) {
        return args -> {
            if (roles.count() == 0) {
                roles.saveAll(List.of(
                    new JobRole("Java Developer", "Backend development using Java and enterprise frameworks"),
                    new JobRole("Python Developer", "Application and data development using Python"),
                    new JobRole("Full Stack Developer", "Frontend and backend web development"),
                    new JobRole("Frontend Developer", "Responsive web interfaces and modern JavaScript"),
                    new JobRole("Backend Developer", "APIs, databases, and server-side systems"),
                    new JobRole("Data Analyst", "Business data analysis, SQL, and visualization"),
                    new JobRole("Data Scientist", "Statistical analysis and machine learning"),
                    new JobRole("AI/ML Engineer", "Applied artificial intelligence systems"),
                    new JobRole("Cloud Engineer", "Cloud platforms and infrastructure"),
                    new JobRole("Software Tester", "Test planning and automation"),
                    new JobRole("DevOps Engineer", "CI/CD, containers, and operations"),
                    new JobRole("Cybersecurity Analyst", "Security monitoring and analysis")
                ));
            }

            if (opportunities.count() == 0) {
                opportunities.saveAll(List.of(
                    buildOpportunity(
                        "Java Backend Developer Intern",
                        "Nimbus Cloud Systems",
                        "Bengaluru / Hybrid",
                        "Internship",
                        "Build and test Spring Boot REST APIs, design MySQL queries, write JUnit integration tests, and collaborate with backend mentors."
                    ),
                    buildOpportunity(
                        "Junior Full Stack Developer",
                        "Veritas Digital Labs",
                        "Remote",
                        "Job",
                        "Develop responsive React user interfaces and Java or Python REST microservices with clean authentication and database integration."
                    ),
                    buildOpportunity(
                        "Python & AI Engineering Intern",
                        "Aether DataWorks",
                        "Hyderabad",
                        "Internship",
                        "Work on FastAPI document pipelines, structured LLM prompt workflows, automated pytest testing, and backend AI tooling."
                    ),
                    buildOpportunity(
                        "Graduate Data Analyst",
                        "QuantEdge Analytics",
                        "Pune / Hybrid",
                        "Job",
                        "Analyze product and operational datasets using SQL and Python, build KPI dashboards, and present data-driven recommendations."
                    ),
                    buildOpportunity(
                        "Frontend React Developer Intern",
                        "PixelForge Studio",
                        "Remote",
                        "Internship",
                        "Build accessible React components, integrate REST APIs with clean state handling, and improve web responsiveness across devices."
                    )
                ));
            }

            if (!adminEmail.isBlank() && !adminPassword.isBlank() && users.findByEmailIgnoreCase(adminEmail).isEmpty()) {
                User admin = new User();
                admin.setFullName("Initial Administrator");
                admin.setEmail(adminEmail.trim().toLowerCase());
                admin.setPasswordHash(encoder.encode(adminPassword));
                admin.setRole("ADMIN");
                users.save(admin);
            }
        };
    }

    private JobOpportunity buildOpportunity(String title, String company, String location, String typeName, String description) {
        JobOpportunity opportunity = new JobOpportunity();
        opportunity.setTitle(title);
        opportunity.setCompany(company);
        opportunity.setLocation(location);
        opportunity.setTypeName(typeName);
        opportunity.setDescription(description);
        opportunity.setActive(true);
        return opportunity;
    }
}
