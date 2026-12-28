package com.aicareer.careermentor.config;

import com.aicareer.careermentor.jobrole.JobRole;
import com.aicareer.careermentor.jobrole.JobRoleRepository;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataSeeder {
    @Bean CommandLineRunner seedRoles(JobRoleRepository roles){
        return args->{
            if(roles.count()==0){
                roles.saveAll(List.of(
                    new JobRole("Java Developer","Backend development using Java and enterprise frameworks"),
                    new JobRole("Python Developer","Application and data development using Python"),
                    new JobRole("Full Stack Developer","Frontend and backend web development"),
                    new JobRole("Frontend Developer","Responsive web interfaces and modern JavaScript"),
                    new JobRole("Backend Developer","APIs, databases, and server-side systems"),
                    new JobRole("Data Analyst","Business data analysis, SQL, and visualization"),
                    new JobRole("Data Scientist","Statistical analysis and machine learning"),
                    new JobRole("AI/ML Engineer","Applied artificial intelligence systems"),
                    new JobRole("Cloud Engineer","Cloud platforms and infrastructure"),
                    new JobRole("Software Tester","Test planning and automation"),
                    new JobRole("DevOps Engineer","CI/CD, containers, and operations"),
                    new JobRole("Cybersecurity Analyst","Security monitoring and analysis")));
            }
        };
    }
}
