package com.aicareer.careermentor.career;

import com.aicareer.careermentor.ai.GeminiService;
import com.aicareer.careermentor.resume.ResumeAnalysis;
import com.aicareer.careermentor.resume.ResumeAnalysisRepository;
import com.aicareer.careermentor.roadmap.CareerRoadmap;
import com.aicareer.careermentor.roadmap.RoadmapItem;
import com.aicareer.careermentor.roadmap.RoadmapRepository;
import com.aicareer.careermentor.user.User;
import com.aicareer.careermentor.user.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.security.Principal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class CareerController {
    private final GeminiService gemini;
    private final UserRepository users;
    private final ResumeAnalysisRepository analyses;
    private final RoadmapRepository roadmaps;
    private final ObjectMapper mapper = new ObjectMapper();

    public CareerController(GeminiService gemini,
                            UserRepository users,
                            ResumeAnalysisRepository analyses,
                            RoadmapRepository roadmaps) {
        this.gemini = gemini;
        this.users = users;
        this.analyses = analyses;
        this.roadmaps = roadmaps;
    }

    @PostMapping("/interview/generate")
    public Map<String, Object> interview(Principal principal, @RequestBody(required = false) Map<String, Object> body) {
        User student = user(principal);
        Map<String, Object> payload = body == null ? Map.of() : body;
        String requestedRole = Objects.toString(payload.get("role"), "").trim();
        String focus = Objects.toString(payload.get("focus"), "").trim();
        boolean useResumeContext = !Boolean.FALSE.equals(payload.get("useResumeContext"));

        Optional<ResumeAnalysis> latestAnalysis = analyses.findByUserIdOrderByIdDesc(student.getId()).stream().findFirst();
        String role = requestedRole;
        if (role.isBlank() && latestAnalysis.isPresent() && latestAnalysis.get().getTargetRole() != null) {
            role = latestAnalysis.get().getTargetRole();
        }
        if (role.isBlank()) {
            role = "Software Developer";
        }

        StringBuilder context = new StringBuilder();
        boolean usedResume = false;
        String resumeFilename = "";
        if (useResumeContext && latestAnalysis.isPresent()) {
            ResumeAnalysis analysis = latestAnalysis.get();
            usedResume = true;
            if (analysis.getResume() != null && analysis.getResume().getOriginalFilename() != null) {
                resumeFilename = analysis.getResume().getOriginalFilename();
            }
            try {
                JsonNode root = mapper.readTree(analysis.getResultJson());
                context.append("\nStudent Resume Context:")
                    .append("\n- Target Role in Analysis: ").append(root.path("targetRole").asText(role))
                    .append("\n- Candidate Skills: ").append(root.path("candidateSkills").toString())
                    .append("\n- Missing Skills: ").append(root.path("missingSkills").toString())
                    .append("\n- Projects: ").append(root.path("extractedProfile").path("projects").toString())
                    .append("\n- Experience: ").append(root.path("extractedProfile").path("experience").toString())
                    .append("\n- Summary: ").append(root.path("resumeSummary").asText(""));
            } catch (Exception ignored) {}
        }

        String focusClause = focus.isBlank() ? "" : "\nAdditional interview focus requested by student: " + focus + ".";
        String prompt = """
            Generate a comprehensive interview preparation set of 10 questions for a student targeting the role: %s.%s%s
            Cover all 5 categories across the 10 questions:
            - Technical (2 questions)
            - Programming (2 questions)
            - Role-specific (2 questions)
            - Resume-based (2 questions grounded in the student's projects/skills when resume context is provided)
            - HR (2 behavioral/situational questions)
            Return a valid JSON array only. Each element MUST include:
            {
              "category": "Technical | Programming | Role-specific | Resume-based | HR",
              "topic": "short topic label",
              "difficulty": "Easy | Medium | Hard",
              "question": "clear interview question",
              "sampleAnswer": "concise, well-structured model answer (3-5 sentences)",
              "expectedAnswerPoints": ["point 1", "point 2", "point 3"],
              "preparationTip": "practical preparation tip"
            }
            """.formatted(role, focusClause, context.toString());

        GeminiService.AiResult ai = gemini.generateJsonDetailed(prompt);
        if (!ai.success()) {
            throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "AI interview preparation is unavailable: " + ai.error()
            );
        }

        try {
            JsonNode root = mapper.readTree(ai.content());
            JsonNode questionsNode = root.isArray() ? root : root.path("questions");
            if (!questionsNode.isArray() || questionsNode.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Gemini returned an empty interview question list");
            }
            List<Map<String, Object>> questionsList = mapper.convertValue(
                questionsNode,
                new TypeReference<List<Map<String, Object>>>() {}
            );
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("role", role);
            res.put("source", "Gemini");
            res.put("usedResumeContext", usedResume);
            res.put("resumeFilename", resumeFilename);
            res.put("questions", questionsList);
            return res;
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Gemini returned invalid interview JSON");
        }
    }

    @GetMapping("/interview/questions")
    public Map<String, Object> questions(Principal principal) {
        User student = user(principal);
        Optional<ResumeAnalysis> latest = analyses.findByUserIdOrderByIdDesc(student.getId()).stream().findFirst();
        List<String> topics = new ArrayList<>();
        String targetRole = "";
        if (latest.isPresent()) {
            targetRole = Objects.toString(latest.get().getTargetRole(), "");
            try {
                JsonNode root = mapper.readTree(latest.get().getResultJson());
                root.path("interviewTopics").forEach(n -> {
                    String t = n.asText("").trim();
                    if (!t.isEmpty()) topics.add(t);
                });
            } catch (Exception ignored) {}
        }
        return Map.of(
            "targetRole", targetRole,
            "recommendedTopics", topics,
            "hasResumeAnalysis", latest.isPresent()
        );
    }

    @PostMapping("/chat")
    public Map<String, Object> chat(Principal principal, @RequestBody(required = false) Map<String, Object> body) {
        User student = user(principal);
        Map<String, Object> payload = body == null ? Map.of() : body;
        String message = Objects.toString(payload.get("message"), "").trim();
        if (message.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a career question");
        }

        Optional<ResumeAnalysis> latestAnalysis = analyses.findByUserIdOrderByIdDesc(student.getId()).stream().findFirst();
        Optional<CareerRoadmap> latestRoadmap = roadmaps.findByStudentIdOrderByCreatedAtDesc(student.getId()).stream().findFirst();

        StringBuilder context = new StringBuilder();
        context.append("Student Profile Context (use to personalize guidance, never expose raw IDs or ask for passwords/private credentials):");
        if (student.getDegree() != null && !student.getDegree().isBlank()) {
            context.append("\n- Degree: ").append(student.getDegree());
        }
        if (student.getBranch() != null && !student.getBranch().isBlank()) {
            context.append("\n- Branch: ").append(student.getBranch());
        }
        if (student.getGraduationYear() != null) {
            context.append("\n- Graduation Year: ").append(student.getGraduationYear());
        }

        String targetRole = "";
        if (latestAnalysis.isPresent()) {
            ResumeAnalysis analysis = latestAnalysis.get();
            targetRole = Objects.toString(analysis.getTargetRole(), "");
            try {
                JsonNode root = mapper.readTree(analysis.getResultJson());
                context.append("\n- Latest Resume Target Role: ").append(root.path("targetRole").asText(targetRole))
                    .append("\n- Skill Match: ").append(root.path("matchPercentage").asInt(0)).append("%")
                    .append("\n- Existing Skills: ").append(root.path("candidateSkills").toString())
                    .append("\n- Missing Skills: ").append(root.path("missingSkills").toString())
                    .append("\n- Resume Summary: ").append(root.path("resumeSummary").asText(""));
            } catch (Exception ignored) {}
        }

        if (latestRoadmap.isPresent()) {
            CareerRoadmap roadmap = latestRoadmap.get();
            if (targetRole.isBlank()) {
                targetRole = Objects.toString(roadmap.getTargetRole(), "");
            }
            long total = roadmap.getItems().size();
            long done = roadmap.getItems().stream().filter(RoadmapItem::isCompleted).count();
            List<String> pending = roadmap.getItems().stream()
                .filter(i -> !i.isCompleted())
                .limit(5)
                .map(RoadmapItem::getTopic)
                .toList();
            context.append("\n- Latest Learning Roadmap: ").append(roadmap.getTitle())
                .append(" (").append(done).append("/").append(total).append(" completed)")
                .append("\n- Next Pending Roadmap Topics: ").append(pending);
        }

        StringBuilder conversation = new StringBuilder();
        Object historyObj = payload.get("history");
        if (historyObj instanceof List<?> historyList && !historyList.isEmpty()) {
            conversation.append("\nRecent Conversation:");
            int start = Math.max(0, historyList.size() - 6);
            for (int i = start; i < historyList.size(); i++) {
                if (historyList.get(i) instanceof Map<?, ?> turn) {
                    String q = Objects.toString(turn.get("question"), "").trim();
                    String a = Objects.toString(turn.get("response"), "").trim();
                    if (!q.isBlank()) conversation.append("\nStudent: ").append(q);
                    if (!a.isBlank()) conversation.append("\nMentor: ").append(a);
                }
            }
        }

        String prompt = """
            You are AI Career Mentor, an expert, supportive, practical career advisor for university students.
            Stay focused on career guidance, target job roles, skill development, learning roadmaps, resume improvement, interview preparation, and job readiness.
            Do not fabricate facts about the student's resume that are not in the provided context. Give concise, structured, actionable advice.

            %s
            %s

            Current Student Question:
            %s
            """.formatted(context.toString(), conversation.toString(), message);

        GeminiService.AiResult ai = gemini.generateDetailed(prompt);
        if (!ai.success()) {
            throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "AI Career Chatbot is unavailable: " + ai.error()
            );
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("source", "Gemini");
        result.put("response", ai.content());
        result.put("contextUsed", Map.of(
            "targetRole", targetRole,
            "hasAnalysis", latestAnalysis.isPresent(),
            "hasRoadmap", latestRoadmap.isPresent()
        ));
        return result;
    }

    private User user(Principal principal) {
        return users.findByEmailIgnoreCase(principal.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }
}
