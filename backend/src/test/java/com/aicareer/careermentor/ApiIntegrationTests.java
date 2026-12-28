package com.aicareer.careermentor;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.aicareer.careermentor.opportunity.JobOpportunity;
import com.aicareer.careermentor.opportunity.JobOpportunityRepository;
import com.aicareer.careermentor.resume.Resume;
import com.aicareer.careermentor.resume.ResumeAnalysis;
import com.aicareer.careermentor.resume.ResumeAnalysisRepository;
import com.aicareer.careermentor.resume.ResumeRepository;
import com.aicareer.careermentor.roadmap.CareerRoadmap;
import com.aicareer.careermentor.roadmap.RoadmapItem;
import com.aicareer.careermentor.roadmap.RoadmapRepository;
import com.aicareer.careermentor.user.User;
import com.aicareer.careermentor.user.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
class ApiIntegrationTests {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JobOpportunityRepository opportunities;
    @Autowired private ResumeRepository resumes;
    @Autowired private ResumeAnalysisRepository analyses;
    @Autowired private RoadmapRepository roadmaps;

    private MockMvc mockMvc;
    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void healthAndJobRolesArePublic() throws Exception {
        mockMvc.perform(get("/api/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ok"));

        mockMvc.perform(get("/api/job-roles"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(10))));
    }

    @Test
    void unauthenticatedProtectedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/api/profile"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/dashboard"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void studentRegistrationLoginAndProfileFlow() throws Exception {
        String registerPayload = """
            {
              "fullName": "Alice Student",
              "email": "alice.test@example.com",
              "password": "Password123!",
              "confirmPassword": "Password123!",
              "degree": "B.Tech",
              "branch": "CSE",
              "graduationYear": 2027
            }
            """;

        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerPayload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.token", not(emptyOrNullString())))
            .andExpect(jsonPath("$.user.role").value("STUDENT"))
            .andReturn();

        // Duplicate email returns 409 Conflict
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerPayload))
            .andExpect(status().isConflict());

        // Login succeeds and returns JWT
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"alice.test@example.com\",\"password\":\"Password123!\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token", not(emptyOrNullString())))
            .andExpect(jsonPath("$.user.email").value("alice.test@example.com"))
            .andReturn();

        String token = mapper.readTree(loginResult.getResponse().getContentAsString()).get("token").asText();

        // Student cannot access admin endpoints
        mockMvc.perform(get("/api/admin/dashboard")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden());

        // Student profile read and update (including empty graduationYear)
        mockMvc.perform(get("/api/profile")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fullName").value("Alice Student"))
            .andExpect(jsonPath("$.passwordHash").doesNotExist());

        mockMvc.perform(put("/api/profile")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Alice Updated\",\"collegeName\":\"State University\",\"graduationYear\":\"\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fullName").value("Alice Updated"))
            .andExpect(jsonPath("$.collegeName").value("State University"))
            .andExpect(jsonPath("$.graduationYear").value(nullValue()));

        // Invalid graduationYear rejected
        mockMvc.perform(put("/api/profile")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"graduationYear\":1800}"))
            .andExpect(status().isBadRequest());

        // Cleanup using same token-owned flow leaves test DB clean if needed
        String regToken = mapper.readTree(regResult.getResponse().getContentAsString()).get("token").asText();
        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + regToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("alice.test@example.com"));
    }

    @Test
    void adminAuthStudentPrivacyAndOpportunityFkSafeDelete() throws Exception {
        User admin = new User();
        admin.setFullName("Test Admin");
        admin.setEmail("admin.test@example.com");
        admin.setPasswordHash(encoder.encode("AdminPass123!"));
        admin.setRole("ADMIN");
        users.save(admin);

        User student = new User();
        student.setFullName("Bob Student");
        student.setEmail("bob.test@example.com");
        student.setPasswordHash(encoder.encode("BobPass123!"));
        student.setRole("STUDENT");
        users.save(student);

        String adminToken = loginAndGetToken("admin.test@example.com", "AdminPass123!");
        String studentToken = loginAndGetToken("bob.test@example.com", "BobPass123!");

        // Admin dashboard counts only STUDENT records cleanly
        mockMvc.perform(get("/api/admin/dashboard")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.students", greaterThanOrEqualTo(1)))
            .andExpect(jsonPath("$.admins", greaterThanOrEqualTo(1)))
            .andExpect(jsonPath("$.resumes", greaterThanOrEqualTo(0)))
            .andExpect(jsonPath("$.roadmaps", greaterThanOrEqualTo(0)));

        // Seeded opportunities exist cleanly and include external applyLinks
        mockMvc.perform(get("/api/opportunities")
                .header("Authorization", "Bearer " + studentToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(5))))
            .andExpect(jsonPath("$[0].applyUrl", startsWith("https://")))
            .andExpect(jsonPath("$[0].applyLinks.linkedin", containsString("linkedin.com/jobs/search")))
            .andExpect(jsonPath("$[0].applyLinks.internshala", containsString("internshala.com/")))
            .andExpect(jsonPath("$[0].applyLinks.naukri", containsString("naukri.com/")));

        // Admin students list must NEVER leak passwordHash
        mockMvc.perform(get("/api/admin/students")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.email=='bob.test@example.com')].passwordHash").doesNotExist())
            .andExpect(jsonPath("$[?(@.email=='admin.test@example.com')]").isEmpty());

        // Admin creates opportunity
        MvcResult created = mockMvc.perform(post("/api/admin/opportunities")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Backend Intern\",\"company\":\"Acme Tech\",\"location\":\"Remote\",\"typeName\":\"Internship\",\"description\":\"Java Spring role\",\"active\":true}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.title").value("Backend Intern"))
            .andReturn();

        long oppId = mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // Student filters, views details, and saves opportunity
        mockMvc.perform(get("/api/opportunities?type=Internship&search=Acme")
                .header("Authorization", "Bearer " + studentToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id==" + oppId + ")].title").value(hasItem("Backend Intern")));

        mockMvc.perform(post("/api/opportunities/" + oppId + "/save")
                .header("Authorization", "Bearer " + studentToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.saved").value(true));

        mockMvc.perform(get("/api/opportunities/" + oppId)
                .header("Authorization", "Bearer " + studentToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.saved").value(true));

        // Admin updates opportunity
        mockMvc.perform(put("/api/admin/opportunities/" + oppId)
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Senior Backend Intern\",\"location\":\"Hybrid\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.title").value("Senior Backend Intern"))
            .andExpect(jsonPath("$.location").value("Hybrid"));

        // Admin deletes saved opportunity cleanly without FK constraint failure
        mockMvc.perform(delete("/api/admin/opportunities/" + oppId)
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deleted").value(true));
    }

    @Test
    void ownershipAndValidationChecksWorkWithoutFakeGeminiData() throws Exception {
        User owner = new User();
        owner.setFullName("Owner Student");
        owner.setEmail("owner.test@example.com");
        owner.setPasswordHash(encoder.encode("Pass123!"));
        owner.setRole("STUDENT");
        users.save(owner);

        User other = new User();
        other.setFullName("Other Student");
        other.setEmail("other.test@example.com");
        other.setPasswordHash(encoder.encode("Pass123!"));
        other.setRole("STUDENT");
        users.save(other);

        Resume r = new Resume();
        r.setUser(owner);
        r.setOriginalFilename("owner.pdf");
        r.setExtractedText("Java Spring Boot SQL Git REST APIs B.Tech Computer Science");
        resumes.save(r);

        CareerRoadmap roadmap = new CareerRoadmap();
        roadmap.setStudent(owner);
        roadmap.setTitle("Java Roadmap");
        roadmap.setTargetRole("Java Developer");
        RoadmapItem item = new RoadmapItem();
        item.setRoadmap(roadmap);
        item.setPhase("Stage 1");
        item.setTopic("Spring Boot");
        roadmap.getItems().add(item);
        roadmaps.save(roadmap);

        String otherToken = loginAndGetToken("other.test@example.com", "Pass123!");
        String ownerToken = loginAndGetToken("owner.test@example.com", "Pass123!");

        // Ownership enforcement
        mockMvc.perform(get("/api/resumes/" + r.getId())
                .header("Authorization", "Bearer " + otherToken))
            .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/roadmaps/items/" + item.getId() + "/status")
                .header("Authorization", "Bearer " + otherToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"completed\":true}"))
            .andExpect(status().isForbidden());

        // Owner updates roadmap progress
        mockMvc.perform(patch("/api/roadmaps/items/" + item.getId() + "/status")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"completed\":true}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.completed").value(true))
            .andExpect(jsonPath("$.progressPercentage").value(100));

        // Unsupported file extension rejected cleanly
        MockMultipartFile txt = new MockMultipartFile("file", "bad.txt", "text/plain", "hello".getBytes());
        mockMvc.perform(multipart("/api/resumes/upload").file(txt)
                .header("Authorization", "Bearer " + ownerToken))
            .andExpect(status().isUnsupportedMediaType());

        // When Gemini key is unconfigured in test profile, AI endpoints fail explicitly with 503 (never fake mock data)
        mockMvc.perform(post("/api/interview/generate")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"Java Developer\"}"))
            .andExpect(status().isServiceUnavailable());

        mockMvc.perform(post("/api/chat")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"How do I prepare for backend interviews?\"}"))
            .andExpect(status().isServiceUnavailable());
    }

    @Test
    void personalizedOpportunityRecommendationsRankByRoleAndSkills() throws Exception {
        User newbie = new User();
        newbie.setFullName("Newbie Student");
        newbie.setEmail("newbie.rec@example.com");
        newbie.setPasswordHash(encoder.encode("Pass123!"));
        newbie.setRole("STUDENT");
        users.save(newbie);

        String newbieToken = loginAndGetToken("newbie.rec@example.com", "Pass123!");

        // Student with no analysis/roadmap gets guided prompt flag
        mockMvc.perform(get("/api/opportunities/recommended")
                .header("Authorization", "Bearer " + newbieToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hasPersonalization").value(false))
            .andExpect(jsonPath("$.opportunities", hasSize(0)));

        // Save resume + analysis for Java Developer
        Resume r = new Resume();
        r.setUser(newbie);
        r.setOriginalFilename("java_student.pdf");
        r.setExtractedText("Java Spring Boot MySQL REST APIs JUnit");
        resumes.save(r);

        ResumeAnalysis analysis = new ResumeAnalysis();
        analysis.setUser(newbie);
        analysis.setResume(r);
        analysis.setTargetRole("Java Developer");
        analysis.setResultJson("""
            {
              "targetRole": "Java Developer",
              "candidateSkills": ["Java", "Spring Boot", "MySQL", "REST APIs"],
              "matchingSkills": ["Java", "Spring Boot", "MySQL"],
              "missingSkills": ["Docker"],
              "matchPercentage": 75
            }
            """);
        analyses.save(analysis);

        mockMvc.perform(get("/api/opportunities/recommended")
                .header("Authorization", "Bearer " + newbieToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hasPersonalization").value(true))
            .andExpect(jsonPath("$.targetRole").value("Java Developer"))
            .andExpect(jsonPath("$.targetRoleLinks.linkedin", containsString("linkedin.com/jobs/search")))
            .andExpect(jsonPath("$.opportunities", hasSize(greaterThanOrEqualTo(1))))
            .andExpect(jsonPath("$.opportunities[0].title").value("Java Backend Developer Intern"))
            .andExpect(jsonPath("$.opportunities[0].matchScore", greaterThan(50)))
            .andExpect(jsonPath("$.opportunities[0].applyUrl", startsWith("https://")))
            .andExpect(jsonPath("$.opportunities[0].applyLinks.naukri", containsString("naukri.com/")))
            .andExpect(jsonPath("$.opportunities[0].matchedSkills", hasItems("Java", "Spring Boot", "MySQL")));

        // Verify admin role normalization even if stored with ROLE_ prefix
        User prefixedAdmin = new User();
        prefixedAdmin.setFullName("Prefixed Admin");
        prefixedAdmin.setEmail("prefixed.admin@example.com");
        prefixedAdmin.setPasswordHash(encoder.encode("AdminPass123!"));
        prefixedAdmin.setRole("ROLE_ADMIN");
        users.save(prefixedAdmin);

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"prefixed.admin@example.com\",\"password\":\"AdminPass123!\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("ADMIN"))
            .andExpect(jsonPath("$.user.role").value("ADMIN"));
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode json = mapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }
}
