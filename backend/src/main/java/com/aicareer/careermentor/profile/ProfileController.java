package com.aicareer.careermentor.profile;

import com.aicareer.careermentor.opportunity.SavedOpportunityRepository;
import com.aicareer.careermentor.resume.ResumeAnalysis;
import com.aicareer.careermentor.resume.ResumeAnalysisRepository;
import com.aicareer.careermentor.resume.ResumeRepository;
import com.aicareer.careermentor.roadmap.CareerRoadmap;
import com.aicareer.careermentor.roadmap.RoadmapRepository;
import com.aicareer.careermentor.user.User;
import com.aicareer.careermentor.user.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.security.Principal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {
    private final UserRepository users;
    private final ResumeRepository resumes;
    private final ResumeAnalysisRepository analyses;
    private final RoadmapRepository roadmaps;
    private final SavedOpportunityRepository savedOpportunities;
    private final ObjectMapper mapper = new ObjectMapper();

    public ProfileController(UserRepository users,
                             ResumeRepository resumes,
                             ResumeAnalysisRepository analyses,
                             RoadmapRepository roadmaps,
                             SavedOpportunityRepository savedOpportunities) {
        this.users = users;
        this.resumes = resumes;
        this.analyses = analyses;
        this.roadmaps = roadmaps;
        this.savedOpportunities = savedOpportunities;
    }

    @GetMapping
    public Map<String, Object> get(Principal principal) {
        return view(user(principal));
    }

    @PutMapping
    public Map<String, Object> update(Principal principal, @RequestBody Map<String, Object> body) {
        User u = user(principal);
        if (body.containsKey("fullName")) {
            String fullName = body.get("fullName") == null ? "" : body.get("fullName").toString().trim();
            if (fullName.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Full name cannot be empty");
            }
            if (fullName.length() > 150) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Full name must be 150 characters or fewer");
            }
            u.setFullName(fullName);
        }
        if (body.containsKey("phoneNumber")) {
            u.setPhoneNumber(cleanOptional(body.get("phoneNumber"), 30));
        }
        if (body.containsKey("collegeName")) {
            u.setCollegeName(cleanOptional(body.get("collegeName"), 150));
        }
        if (body.containsKey("degree")) {
            u.setDegree(cleanOptional(body.get("degree"), 100));
        }
        if (body.containsKey("branch")) {
            u.setBranch(cleanOptional(body.get("branch"), 100));
        }
        if (body.containsKey("graduationYear")) {
            Object rawYear = body.get("graduationYear");
            if (rawYear == null || rawYear.toString().isBlank() || "0".equals(rawYear.toString().trim())) {
                u.setGraduationYear(null);
            } else {
                try {
                    int year = Integer.parseInt(rawYear.toString().trim());
                    if (year < 1950 || year > 2100) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Graduation year must be between 1950 and 2100");
                    }
                    u.setGraduationYear(year);
                } catch (NumberFormatException ex) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Graduation year must be a valid number");
                }
            }
        }
        return view(users.save(u));
    }

    private User user(Principal p) {
        return users.findByEmailIgnoreCase(p.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private String cleanOptional(Object value, int maxLen) {
        if (value == null) return null;
        String trimmed = value.toString().trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }

    private Map<String, Object> view(User u) {
        Optional<ResumeAnalysis> latestAnalysis = analyses.findByUserIdOrderByIdDesc(u.getId()).stream().findFirst();
        Optional<CareerRoadmap> latestRoadmap = roadmaps.findByStudentIdOrderByCreatedAtDesc(u.getId()).stream().findFirst();

        String latestTargetRole = "";
        List<String> extractedSkills = new ArrayList<>();
        Integer latestMatchPercentage = null;

        if (latestAnalysis.isPresent()) {
            ResumeAnalysis analysis = latestAnalysis.get();
            if (analysis.getTargetRole() != null) {
                latestTargetRole = analysis.getTargetRole();
            }
            try {
                JsonNode node = mapper.readTree(analysis.getResultJson());
                if (latestTargetRole.isBlank() && node.hasNonNull("targetRole")) {
                    latestTargetRole = node.path("targetRole").asText("");
                }
                if (node.has("matchPercentage") && node.get("matchPercentage").isNumber()) {
                    latestMatchPercentage = node.get("matchPercentage").asInt();
                }
                if (node.has("candidateSkills") && node.get("candidateSkills").isArray()) {
                    node.get("candidateSkills").forEach(item -> {
                        String val = item.asText("").trim();
                        if (!val.isEmpty()) extractedSkills.add(val);
                    });
                }
            } catch (Exception ignored) {}
        }
        if (latestTargetRole.isBlank() && latestRoadmap.isPresent() && latestRoadmap.get().getTargetRole() != null) {
            latestTargetRole = latestRoadmap.get().getTargetRole();
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", u.getId());
        data.put("fullName", u.getFullName() == null ? "" : u.getFullName());
        data.put("email", u.getEmail() == null ? "" : u.getEmail());
        data.put("role", u.getRole() == null ? "STUDENT" : u.getRole());
        data.put("phoneNumber", u.getPhoneNumber() == null ? "" : u.getPhoneNumber());
        data.put("collegeName", u.getCollegeName() == null ? "" : u.getCollegeName());
        data.put("degree", u.getDegree() == null ? "" : u.getDegree());
        data.put("branch", u.getBranch() == null ? "" : u.getBranch());
        data.put("graduationYear", u.getGraduationYear());
        data.put("createdAt", u.getCreatedAt());
        data.put("latestTargetRole", latestTargetRole);
        data.put("extractedSkills", extractedSkills);
        data.put("latestMatchPercentage", latestMatchPercentage);
        data.put("resumeCount", resumes.countByUserId(u.getId()));
        data.put("analysisCount", analyses.countByUserId(u.getId()));
        data.put("roadmapCount", roadmaps.countByStudentId(u.getId()));
        data.put("savedOpportunityCount", savedOpportunities.countByUserId(u.getId()));
        return data;
    }
}
