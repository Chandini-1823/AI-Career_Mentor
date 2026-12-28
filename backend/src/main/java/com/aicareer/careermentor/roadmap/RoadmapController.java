package com.aicareer.careermentor.roadmap;

import com.aicareer.careermentor.ai.GeminiService;
import com.aicareer.careermentor.resource.LearningResource;
import com.aicareer.careermentor.resource.LearningResourceRepository;
import com.aicareer.careermentor.resume.ResumeAnalysis;
import com.aicareer.careermentor.resume.ResumeAnalysisRepository;
import com.aicareer.careermentor.user.User;
import com.aicareer.careermentor.user.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.security.Principal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/roadmaps")
public class RoadmapController {
    private final RoadmapRepository roadmaps;
    private final RoadmapItemRepository items;
    private final UserRepository users;
    private final GeminiService gemini;
    private final ResumeAnalysisRepository analyses;
    private final LearningResourceRepository resources;
    private final ObjectMapper mapper = new ObjectMapper();

    public RoadmapController(RoadmapRepository roadmaps,
                             RoadmapItemRepository items,
                             UserRepository users,
                             GeminiService gemini,
                             ResumeAnalysisRepository analyses,
                             LearningResourceRepository resources) {
        this.roadmaps = roadmaps;
        this.items = items;
        this.users = users;
        this.gemini = gemini;
        this.analyses = analyses;
        this.resources = resources;
    }

    @GetMapping
    public List<Map<String, Object>> all(Principal principal) {
        return roadmaps.findByStudentIdOrderByCreatedAtDesc(user(principal).getId()).stream()
            .map(this::view)
            .toList();
    }

    @GetMapping("/{id}")
    public Map<String, Object> one(Principal principal, @PathVariable Long id) {
        return view(owned(principal, id));
    }

    @PostMapping("/generate")
    @Transactional
    public Map<String, Object> generate(Principal principal,
                                        @RequestParam(defaultValue = "Full Stack Developer") String role,
                                        @RequestParam(required = false) Long analysisId) {
        User student = user(principal);
        String cleanRole = (role == null || role.isBlank()) ? "Full Stack Developer" : role.trim();
        String gapContext = buildAnalysisContext(student, cleanRole, analysisId);
        String resourceContext = buildResourceContext();

        String prompt = """
            Generate a structured, personalized learning roadmap for a student targeting the role: %s.%s%s
            Return valid JSON only matching this structure:
            {
              "title": "%s Personalized Learning Roadmap",
              "items": [
                {
                  "phase": "Stage 1: Foundations",
                  "topic": "Specific skill or topic",
                  "description": "Why this matters and what to cover",
                  "priority": "High",
                  "estimatedDuration": "1-2 weeks",
                  "learningResource": "Recommended official docs, course, or practice platform",
                  "practicalTask": "Hands-on exercise to validate understanding",
                  "miniProject": "Concrete portfolio mini-project idea"
                }
              ]
            }
            Include 6 to 8 ordered stages/items progressing from core gaps to portfolio readiness. Keep priority strictly one of High, Medium, or Low.
            """.formatted(cleanRole, gapContext, resourceContext, cleanRole);

        GeminiService.AiResult ai = gemini.generateJsonDetailed(prompt);
        if (!ai.success()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, ai.error());
        }

        CareerRoadmap roadmap = new CareerRoadmap();
        roadmap.setStudent(student);
        roadmap.setTitle(limit(cleanRole + " Career Roadmap", 255));
        roadmap.setTargetRole(limit(cleanRole, 255));

        try {
            JsonNode root = mapper.readTree(ai.content());
            if (root.hasNonNull("title") && !root.path("title").asText("").isBlank()) {
                roadmap.setTitle(limit(root.path("title").asText(), 255));
            }
            JsonNode itemArray = root.has("items") && root.path("items").isArray() ? root.path("items") : (root.isArray() ? root : null);
            if (itemArray != null) {
                itemArray.forEach(n -> {
                    RoadmapItem built = buildItem(roadmap, n);
                    if (!built.getTopic().isBlank()) {
                        roadmap.getItems().add(built);
                    }
                });
            }
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Gemini returned invalid roadmap JSON");
        }

        if (roadmap.getItems().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Gemini roadmap contained no learning items");
        }

        roadmaps.save(roadmap);
        return view(roadmap);
    }

    @PatchMapping("/items/{itemId}/status")
    @Transactional
    public Map<String, Object> status(Principal principal,
                                      @PathVariable Long itemId,
                                      @RequestBody Map<String, Object> body) {
        RoadmapItem item = items.findById(itemId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Roadmap item not found"));
        CareerRoadmap roadmap = item.getRoadmap();
        if (!roadmap.getStudent().getId().equals(user(principal).getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this roadmap item");
        }
        boolean completed = body != null && Boolean.parseBoolean(Objects.toString(body.get("completed"), "false"));
        item.setCompleted(completed);
        items.save(item);

        long totalCount = roadmap.getItems().size();
        long completedCount = roadmap.getItems().stream().filter(RoadmapItem::isCompleted).count();
        int progressPct = totalCount == 0 ? 0 : (int) Math.round(completedCount * 100.0 / totalCount);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("id", item.getId());
        res.put("completed", item.isCompleted());
        res.put("roadmapId", roadmap.getId());
        res.put("completedCount", completedCount);
        res.put("totalCount", totalCount);
        res.put("progressPercentage", progressPct);
        return res;
    }

    @DeleteMapping("/{id}")
    @Transactional
    public Map<String, Object> delete(Principal principal, @PathVariable Long id) {
        CareerRoadmap roadmap = owned(principal, id);
        roadmaps.delete(roadmap);
        return Map.of("deleted", true, "id", id);
    }

    private String buildAnalysisContext(User student, String role, Long analysisId) {
        Optional<ResumeAnalysis> selected = Optional.empty();
        if (analysisId != null) {
            selected = analyses.findById(analysisId).filter(a -> a.getUser().getId().equals(student.getId()));
        }
        if (selected.isEmpty()) {
            List<ResumeAnalysis> list = analyses.findByUserIdOrderByIdDesc(student.getId());
            selected = list.stream()
                .filter(a -> a.getTargetRole() != null && a.getTargetRole().equalsIgnoreCase(role))
                .findFirst()
                .or(() -> list.stream().findFirst());
        }
        StringBuilder sb = new StringBuilder();
        if (student.getDegree() != null || student.getBranch() != null) {
            sb.append(" Student background: degree=").append(Objects.toString(student.getDegree(), ""))
              .append(", branch=").append(Objects.toString(student.getBranch(), "")).append(".");
        }
        if (selected.isPresent()) {
            try {
                JsonNode root = mapper.readTree(selected.get().getResultJson());
                sb.append(" Base this roadmap directly on the student's saved resume analysis: ")
                  .append("existingSkills=").append(root.path("candidateSkills").toString())
                  .append(", missingSkills=").append(root.path("missingSkills").toString())
                  .append(", requiredSkills=").append(root.path("requiredSkills").toString())
                  .append(", matchPercentage=").append(root.path("matchPercentage").asInt(0)).append("%. ")
                  .append("Prioritize closing missingSkills while building on existingSkills.");
            } catch (Exception ignored) {}
        }
        return sb.toString();
    }

    private String buildResourceContext() {
        List<LearningResource> active = resources.findByActiveTrue();
        if (active.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(" Admin-curated learning resources available: ");
        active.stream().limit(10).forEach(r ->
            sb.append("[").append(r.getTitle()).append(" by ").append(Objects.toString(r.getProvider(), ""))
              .append(" for ").append(Objects.toString(r.getSkill(), "")).append("] "));
        return sb.toString();
    }

    private RoadmapItem buildItem(CareerRoadmap roadmap, JsonNode n) {
        RoadmapItem item = new RoadmapItem();
        item.setRoadmap(roadmap);
        item.setPhase(limit(n.path("phase").asText("Stage"), 255));
        item.setTopic(limit(n.path("topic").asText(""), 255));
        item.setDescription(limit(n.path("description").asText(""), 2000));
        item.setPriority(normalizePriority(n.path("priority").asText("Medium")));
        item.setEstimatedDuration(limit(n.path("estimatedDuration").asText("1 week"), 100));
        item.setLearningResource(limit(n.path("learningResource").asText(""), 1000));
        item.setPracticalTask(limit(n.path("practicalTask").asText(""), 2000));
        item.setMiniProject(limit(n.path("miniProject").asText(""), 2000));
        return item;
    }

    private String normalizePriority(String raw) {
        if (raw == null) return "Medium";
        String lower = raw.toLowerCase(Locale.ROOT);
        if (lower.contains("high")) return "High";
        if (lower.contains("low")) return "Low";
        return "Medium";
    }

    private String limit(String value, int maxLen) {
        if (value == null) return "";
        String trimmed = value.trim();
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }

    private CareerRoadmap owned(Principal principal, Long id) {
        CareerRoadmap roadmap = roadmaps.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Roadmap not found"));
        if (!roadmap.getStudent().getId().equals(user(principal).getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this roadmap");
        }
        return roadmap;
    }

    private User user(Principal principal) {
        return users.findByEmailIgnoreCase(principal.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private Map<String, Object> view(CareerRoadmap r) {
        List<Map<String, Object>> itemViews = r.getItems().stream().map(i -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", i.getId());
            m.put("phase", Objects.toString(i.getPhase(), ""));
            m.put("topic", Objects.toString(i.getTopic(), ""));
            m.put("description", Objects.toString(i.getDescription(), ""));
            m.put("priority", Objects.toString(i.getPriority(), ""));
            m.put("estimatedDuration", Objects.toString(i.getEstimatedDuration(), ""));
            m.put("learningResource", Objects.toString(i.getLearningResource(), ""));
            m.put("practicalTask", Objects.toString(i.getPracticalTask(), ""));
            m.put("miniProject", Objects.toString(i.getMiniProject(), ""));
            m.put("completed", i.isCompleted());
            return m;
        }).toList();

        long totalCount = itemViews.size();
        long completedCount = r.getItems().stream().filter(RoadmapItem::isCompleted).count();
        int progressPct = totalCount == 0 ? 0 : (int) Math.round(completedCount * 100.0 / totalCount);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", r.getId());
        result.put("title", r.getTitle());
        result.put("targetRole", Objects.toString(r.getTargetRole(), ""));
        result.put("createdAt", r.getCreatedAt());
        result.put("source", "Gemini");
        result.put("completedCount", completedCount);
        result.put("totalCount", totalCount);
        result.put("progressPercentage", progressPct);
        result.put("items", itemViews);
        return result;
    }
}
