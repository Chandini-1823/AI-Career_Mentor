package com.aicareer.careermentor.resume;

import com.aicareer.careermentor.ai.GeminiService;
import com.aicareer.careermentor.user.User;
import com.aicareer.careermentor.user.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.security.Principal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {
    private final ResumeRepository resumes;
    private final ResumeAnalysisRepository analyses;
    private final UserRepository users;
    private final GeminiService gemini;
    private final ResumeController resumeController;
    private final ObjectMapper mapper = new ObjectMapper();

    public AnalysisController(ResumeRepository resumes,
                              ResumeAnalysisRepository analyses,
                              UserRepository users,
                              GeminiService gemini,
                              ResumeController resumeController) {
        this.resumes = resumes;
        this.analyses = analyses;
        this.users = users;
        this.gemini = gemini;
        this.resumeController = resumeController;
    }

    @PostMapping("/upload-and-analyze")
    public Map<String, Object> uploadAndAnalyze(Principal p,
                                                @RequestParam("file") MultipartFile file,
                                                @RequestParam("role") String role) {
        String cleanRole = role == null ? "" : role.trim();
        if (cleanRole.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target job role is required");
        }
        Resume resume = resumeController.parseAndSave(p, file);
        ResumeAnalysis analysis = performAnalysis(user(p), resume, cleanRole);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("resume", Map.of(
            "id", resume.getId(),
            "filename", resume.getOriginalFilename(),
            "characters", resume.getExtractedText() == null ? 0 : resume.getExtractedText().length(),
            "uploadedAt", resume.getUploadedAt()
        ));
        response.put("analysis", toDto(analysis));
        return response;
    }

    @PostMapping("/{resumeId}")
    public Map<String, Object> analyze(Principal p,
                                       @PathVariable Long resumeId,
                                       @RequestParam(defaultValue = "Full Stack Developer") String role) {
        User u = user(p);
        Resume r = resumes.findById(resumeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"));
        if (!r.getUser().getId().equals(u.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this resume");
        }
        String cleanRole = (role == null || role.isBlank()) ? "Full Stack Developer" : role.trim();
        return toDto(performAnalysis(u, r, cleanRole));
    }

    @GetMapping
    public List<Map<String, Object>> history(Principal p) {
        User u = user(p);
        return analyses.findByUserIdOrderByIdDesc(u.getId()).stream()
            .map(this::toDto)
            .toList();
    }

    @GetMapping("/latest")
    public Map<String, Object> latest(Principal p) {
        User u = user(p);
        ResumeAnalysis latest = analyses.findByUserIdOrderByIdDesc(u.getId()).stream().findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No resume analysis found"));
        return toDto(latest);
    }

    @GetMapping("/{id}")
    public Map<String, Object> get(Principal p, @PathVariable Long id) {
        ResumeAnalysis a = analyses.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume analysis not found"));
        if (!a.getUser().getId().equals(user(p).getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this analysis");
        }
        return toDto(a);
    }

    private ResumeAnalysis performAnalysis(User u, Resume r, String role) {
        String prompt = """
            Analyze this student resume strictly against the target job role: %s.
            Extract ONLY facts explicitly supported by the resume text. Do NOT invent degrees, jobs, projects, certifications, or skills that are absent.
            Return valid JSON only with these exact keys:
            {
              "resumeSummary": "2-3 sentence factual summary of the candidate",
              "careerReadinessSummary": "Honest assessment of readiness for %s and what bridges any gaps",
              "extractedProfile": {
                "name": "string or empty",
                "email": "string or empty",
                "phone": "string or empty",
                "location": "string or empty",
                "education": ["list of education entries"],
                "technicalSkills": ["list of technical skills"],
                "programmingLanguages": ["list of programming languages"],
                "toolsAndTechnologies": ["list of frameworks, databases, tools"],
                "experience": ["list of work/internship roles or empty"],
                "projects": ["list of projects evidenced in resume"],
                "certifications": ["list of certifications evidenced in resume"]
              },
              "candidateSkills": ["combined list of candidate technical skills found in resume"],
              "requiredSkills": ["8-12 core skills realistically required for %s"],
              "matchingSkills": ["items from requiredSkills clearly evidenced in the resume"],
              "missingSkills": ["items from requiredSkills missing or not evidenced in the resume"],
              "strengths": ["existing strengths supported by the resume"],
              "improvementSkills": ["top priority skills to learn next"],
              "improvementRecommendations": ["concrete, actionable steps to strengthen resume and readiness"],
              "matchPercentage": 0,
              "interviewTopics": ["key interview focus topics based on resume and target role"]
            }
            """.formatted(role, role, role);

        GeminiService.AiResult result = gemini.generateJsonDetailed(prompt + "\n\nResume text:\n" + r.getExtractedText());
        if (!result.success()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, result.error());
        }

        String enrichedJson;
        try {
            JsonNode parsed = mapper.readTree(result.content());
            if (!(parsed instanceof ObjectNode node)) {
                throw new IllegalArgumentException("Expected JSON object");
            }
            normalizeAnalysisNode(node, r, role);
            enrichedJson = node.toString();
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Gemini returned invalid structured analysis");
        }

        ResumeAnalysis a = new ResumeAnalysis();
        a.setResume(r);
        a.setUser(u);
        a.setTargetRole(role);
        a.setResultJson(enrichedJson);
        return analyses.save(a);
    }

    private void normalizeAnalysisNode(ObjectNode node, Resume r, String role) {
        node.put("source", "Gemini");
        node.put("targetRole", role);
        node.put("resumeId", r.getId());
        node.put("resumeFilename", r.getOriginalFilename() == null ? "" : r.getOriginalFilename());
        node.put("analyzedAt", Instant.now().toString());

        JsonNode req = node.get("requiredSkills");
        JsonNode match = node.get("matchingSkills");
        if (req != null && req.isArray() && !req.isEmpty() && match != null && match.isArray()) {
            int computed = (int) Math.round(Math.min(match.size(), req.size()) * 100.0 / req.size());
            node.put("matchPercentage", Math.max(0, Math.min(100, computed)));
        } else if (node.has("matchPercentage") && node.get("matchPercentage").isNumber()) {
            int pct = node.get("matchPercentage").asInt(0);
            node.put("matchPercentage", Math.max(0, Math.min(100, pct)));
        } else {
            node.put("matchPercentage", 0);
        }

        if (!node.has("improvementSkills") && node.has("missingSkills") && node.get("missingSkills").isArray()) {
            ArrayNode copy = mapper.createArrayNode();
            node.get("missingSkills").forEach(copy::add);
            node.set("improvementSkills", copy);
        }
    }

    private Map<String, Object> toDto(ResumeAnalysis a) {
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", a.getId());
        dto.put("resumeId", a.getResume() != null ? a.getResume().getId() : null);
        dto.put("resumeFilename", a.getResume() != null ? a.getResume().getOriginalFilename() : "");
        dto.put("uploadedAt", a.getResume() != null ? a.getResume().getUploadedAt() : null);
        dto.put("targetRole", a.getTargetRole());
        dto.put("resultJson", a.getResultJson());
        try {
            JsonNode parsed = mapper.readTree(a.getResultJson());
            Map<String, Object> analysisMap = mapper.convertValue(parsed, new TypeReference<Map<String, Object>>() {});
            dto.put("analysis", analysisMap);
            dto.put("matchPercentage", parsed.path("matchPercentage").asInt(0));
            dto.put("source", parsed.path("source").asText("Gemini"));
            dto.put("analyzedAt", parsed.path("analyzedAt").asText(""));
        } catch (Exception ignored) {
            dto.put("matchPercentage", 0);
            dto.put("source", "Saved");
        }
        return dto;
    }

    private User user(Principal p) {
        return users.findByEmailIgnoreCase(p.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }
}
