package com.aicareer.careermentor.opportunity;

import com.aicareer.careermentor.resume.ResumeAnalysis;
import com.aicareer.careermentor.resume.ResumeAnalysisRepository;
import com.aicareer.careermentor.roadmap.CareerRoadmap;
import com.aicareer.careermentor.roadmap.RoadmapRepository;
import com.aicareer.careermentor.user.User;
import com.aicareer.careermentor.user.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.*;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/opportunities")
public class OpportunityController {
    private static final Set<String> GENERIC_ROLE_WORDS = Set.of(
        "developer", "engineer", "intern", "internship", "junior", "senior",
        "associate", "graduate", "trainee", "entry", "level", "role", "job", "specialist"
    );

    private final JobOpportunityRepository opportunities;
    private final SavedOpportunityRepository saved;
    private final UserRepository users;
    private final ResumeAnalysisRepository analyses;
    private final RoadmapRepository roadmaps;
    private final ObjectMapper mapper = new ObjectMapper();

    public OpportunityController(JobOpportunityRepository opportunities,
                                 SavedOpportunityRepository saved,
                                 UserRepository users,
                                 ResumeAnalysisRepository analyses,
                                 RoadmapRepository roadmaps) {
        this.opportunities = opportunities;
        this.saved = saved;
        this.users = users;
        this.analyses = analyses;
        this.roadmaps = roadmaps;
    }

    @GetMapping
    public List<Map<String, Object>> all(@RequestParam(required = false) String type,
                                         @RequestParam(required = false) String location,
                                         @RequestParam(required = false) String search) {
        return filterActiveOpportunities(type, location, search).stream()
            .map(opp -> toDto(opp, null))
            .toList();
    }

    @GetMapping("/recommended")
    public Map<String, Object> recommended(Principal principal,
                                           @RequestParam(required = false) String type,
                                           @RequestParam(required = false) String location,
                                           @RequestParam(required = false) String search) {
        User student = user(principal);
        Optional<ResumeAnalysis> latestAnalysis = analyses.findByUserIdOrderByIdDesc(student.getId()).stream().findFirst();
        Optional<CareerRoadmap> latestRoadmap = roadmaps.findByStudentIdOrderByCreatedAtDesc(student.getId()).stream().findFirst();

        String targetRole = "";
        Map<String, String> skillMap = new LinkedHashMap<>();

        if (latestAnalysis.isPresent()) {
            ResumeAnalysis analysis = latestAnalysis.get();
            if (analysis.getTargetRole() != null) {
                targetRole = analysis.getTargetRole().trim();
            }
            try {
                JsonNode root = mapper.readTree(analysis.getResultJson());
                if (targetRole.isBlank() && root.hasNonNull("targetRole")) {
                    targetRole = root.path("targetRole").asText("").trim();
                }
                collectSkills(root.path("candidateSkills"), skillMap);
                collectSkills(root.path("matchingSkills"), skillMap);
                JsonNode profile = root.path("extractedProfile");
                collectSkills(profile.path("technicalSkills"), skillMap);
                collectSkills(profile.path("programmingLanguages"), skillMap);
                collectSkills(profile.path("toolsAndTechnologies"), skillMap);
            } catch (Exception ignored) {}
        }

        if (targetRole.isBlank() && latestRoadmap.isPresent() && latestRoadmap.get().getTargetRole() != null) {
            targetRole = latestRoadmap.get().getTargetRole().trim();
        }

        boolean hasAnalysis = latestAnalysis.isPresent();
        boolean hasPersonalization = hasAnalysis || !targetRole.isBlank();

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("hasAnalysis", hasAnalysis);
        response.put("hasPersonalization", hasPersonalization);
        response.put("targetRole", targetRole);
        response.put("studentSkills", List.copyOf(skillMap.values()));
        response.put("targetRoleLinks", targetRole.isBlank() ? Map.of() : buildApplyLinks(targetRole, "", ""));

        if (!hasPersonalization) {
            response.put("opportunities", List.of());
            return response;
        }

        Set<Long> savedIds = new HashSet<>();
        saved.findByUserIdOrderBySavedAtDesc(student.getId())
            .forEach(s -> savedIds.add(s.getOpportunity().getId()));

        List<String> roleKeywords = extractRoleKeywords(targetRole);
        List<String> branchKeywords = extractRoleKeywords(Objects.toString(student.getBranch(), ""));

        List<Map<String, Object>> scored = new ArrayList<>();
        for (JobOpportunity opp : filterActiveOpportunities(type, location, search)) {
            Map<String, Object> scoredItem = scoreOpportunity(
                opp,
                targetRole,
                roleKeywords,
                branchKeywords,
                skillMap,
                savedIds.contains(opp.getId())
            );
            int score = (int) scoredItem.get("matchScore");
            if (score > 0) {
                scored.add(scoredItem);
            }
        }

        scored.sort((a, b) -> {
            int cmp = Integer.compare((int) b.get("matchScore"), (int) a.get("matchScore"));
            if (cmp != 0) return cmp;
            @SuppressWarnings("unchecked")
            List<String> sa = (List<String>) a.get("matchedSkills");
            @SuppressWarnings("unchecked")
            List<String> sb = (List<String>) b.get("matchedSkills");
            return Integer.compare(sb.size(), sa.size());
        });

        response.put("opportunities", scored);
        return response;
    }

    @GetMapping("/{id}")
    public Map<String, Object> one(Principal principal, @PathVariable Long id) {
        JobOpportunity opp = opportunities.findById(id)
            .filter(JobOpportunity::isActive)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Opportunity not found"));
        User user = user(principal);
        boolean isSaved = saved.findByUserIdAndOpportunityId(user.getId(), id).isPresent();
        return toDto(opp, isSaved);
    }

    @PostMapping("/{id}/save")
    public Map<String, Object> save(Principal principal, @PathVariable Long id) {
        User user = user(principal);
        JobOpportunity opportunity = opportunities.findById(id)
            .filter(JobOpportunity::isActive)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Opportunity not found"));
        if (saved.findByUserIdAndOpportunityId(user.getId(), id).isEmpty()) {
            SavedOpportunity record = new SavedOpportunity();
            record.setUser(user);
            record.setOpportunity(opportunity);
            saved.save(record);
        }
        return Map.of("saved", true, "opportunityId", id);
    }

    @DeleteMapping("/{id}/save")
    @Transactional
    public Map<String, Object> unsave(Principal principal, @PathVariable Long id) {
        saved.deleteByUserIdAndOpportunityId(user(principal).getId(), id);
        return Map.of("saved", false, "opportunityId", id);
    }

    @GetMapping("/saved")
    public List<Map<String, Object>> saved(Principal principal) {
        return saved.findByUserIdOrderBySavedAtDesc(user(principal).getId()).stream()
            .map(SavedOpportunity::getOpportunity)
            .filter(JobOpportunity::isActive)
            .map(opp -> toDto(opp, true))
            .toList();
    }

    private List<JobOpportunity> filterActiveOpportunities(String type, String location, String search) {
        String typeFilter = type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
        String locationFilter = location == null ? "" : location.trim().toLowerCase(Locale.ROOT);
        String searchFilter = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        return opportunities.findByActiveTrue().stream()
            .filter(o -> typeFilter.isEmpty() || contains(o.getTypeName(), typeFilter))
            .filter(o -> locationFilter.isEmpty() || contains(o.getLocation(), locationFilter))
            .filter(o -> searchFilter.isEmpty()
                || contains(o.getTitle(), searchFilter)
                || contains(o.getCompany(), searchFilter)
                || contains(o.getLocation(), searchFilter)
                || contains(o.getDescription(), searchFilter))
            .toList();
    }

    private Map<String, Object> toDto(JobOpportunity opp, Boolean isSaved) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", opp.getId());
        item.put("title", opp.getTitle());
        item.put("company", opp.getCompany());
        item.put("location", opp.getLocation());
        item.put("typeName", opp.getTypeName());
        item.put("description", opp.getDescription());
        item.put("active", opp.isActive());
        if (isSaved != null) {
            item.put("saved", isSaved);
        }
        Map<String, String> links = buildApplyLinks(opp.getTitle(), opp.getLocation(), opp.getTypeName());
        boolean isIntern = isInternship(opp.getTitle(), opp.getTypeName());
        item.put("applyUrl", isIntern ? links.get("internshala") : links.get("linkedin"));
        item.put("applyLinks", links);
        return item;
    }

    private Map<String, Object> scoreOpportunity(JobOpportunity opp,
                                                 String targetRole,
                                                 List<String> roleKeywords,
                                                 List<String> branchKeywords,
                                                 Map<String, String> skillMap,
                                                 boolean isSaved) {
        String title = Objects.toString(opp.getTitle(), "");
        String company = Objects.toString(opp.getCompany(), "");
        String desc = Objects.toString(opp.getDescription(), "");
        String fullText = (title + " " + company + " " + desc).toLowerCase(Locale.ROOT);
        String titleLower = title.toLowerCase(Locale.ROOT);

        int rolePoints = 0;
        boolean roleMatched = false;
        String lowerTargetRole = targetRole.toLowerCase(Locale.ROOT);

        if (!lowerTargetRole.isBlank() && containsToken(fullText, lowerTargetRole)) {
            rolePoints = titleLower.contains(lowerTargetRole) ? 45 : 35;
            roleMatched = true;
        } else if (!roleKeywords.isEmpty()) {
            long titleHits = roleKeywords.stream().filter(kw -> containsToken(titleLower, kw)).count();
            long descHits = roleKeywords.stream().filter(kw -> containsToken(fullText, kw)).count();
            if (titleHits > 0) {
                rolePoints = (int) Math.min(40, 25 + (titleHits * 10));
                roleMatched = true;
            } else if (descHits > 0) {
                rolePoints = (int) Math.min(30, 15 + (descHits * 8));
                roleMatched = true;
            }
        }

        List<String> matchedSkills = new ArrayList<>();
        for (Map.Entry<String, String> entry : skillMap.entrySet()) {
            String key = entry.getKey();
            if (containsToken(fullText, key)) {
                matchedSkills.add(entry.getValue());
            }
        }

        int skillPoints = 0;
        if (!matchedSkills.isEmpty()) {
            int expectedBaseline = Math.max(2, Math.min(skillMap.size(), 4));
            skillPoints = (int) Math.min(50, Math.round((matchedSkills.size() * 50.0) / expectedBaseline));
        }

        int branchPoints = 0;
        boolean branchMatched = branchKeywords.stream().anyMatch(kw -> containsToken(fullText, kw));
        if (branchMatched) {
            branchPoints = 5;
        }

        int totalScore = Math.min(100, rolePoints + skillPoints + branchPoints);

        String reason;
        if (roleMatched && !matchedSkills.isEmpty()) {
            reason = "Matches your target role (" + targetRole + ") and skills (" + String.join(", ", matchedSkills.stream().limit(4).toList()) + ")";
        } else if (roleMatched) {
            reason = "Matches your target role: " + targetRole;
        } else if (!matchedSkills.isEmpty()) {
            reason = "Matches your resume skills: " + String.join(", ", matchedSkills.stream().limit(4).toList());
        } else if (branchMatched) {
            reason = "Aligns with your academic specialization";
        } else {
            reason = "";
        }

        Map<String, Object> item = toDto(opp, isSaved);
        item.put("matchScore", totalScore);
        item.put("matchedSkills", matchedSkills);
        item.put("roleMatched", roleMatched);
        item.put("matchReason", reason);
        return item;
    }

    private Map<String, String> buildApplyLinks(String rawTitle, String rawLocation, String rawType) {
        String cleanTitle = Objects.toString(rawTitle, "").trim();
        String primaryCity = extractPrimaryCity(rawLocation);
        boolean internship = isInternship(cleanTitle, rawType);

        String encodedTitle = encodeParam(cleanTitle);
        String encodedKeywords = encodePathSegment(cleanTitle);
        String titleSlug = slugify(cleanTitle);
        String citySlug = slugify(primaryCity);

        String linkedin = "https://www.linkedin.com/jobs/search/?keywords=" + encodedTitle
            + (primaryCity.isBlank() ? "" : "&location=" + encodeParam(primaryCity));

        String internshala = (internship ? "https://internshala.com/internships/keywords-" : "https://internshala.com/jobs/keywords-")
            + encodedKeywords + "/";

        String naukriPath = titleSlug.isBlank() ? "software-jobs" : titleSlug + "-jobs";
        if (!citySlug.isBlank() && !"remote".equals(citySlug)) {
            naukriPath += "-in-" + citySlug;
        }
        String naukri = "https://www.naukri.com/" + naukriPath + "?k=" + encodedTitle
            + (!primaryCity.isBlank() && !"remote".equalsIgnoreCase(primaryCity) ? "&l=" + encodeParam(primaryCity) : "");

        Map<String, String> links = new LinkedHashMap<>();
        links.put("linkedin", linkedin);
        links.put("internshala", internshala);
        links.put("naukri", naukri);
        return links;
    }

    private boolean isInternship(String title, String typeName) {
        String t = Objects.toString(typeName, "").toLowerCase(Locale.ROOT);
        String ttl = Objects.toString(title, "").toLowerCase(Locale.ROOT);
        return t.contains("intern") || ttl.contains("intern");
    }

    private String extractPrimaryCity(String rawLocation) {
        if (rawLocation == null || rawLocation.isBlank()) return "";
        String first = rawLocation.split("[/,|]")[0].trim();
        if (first.equalsIgnoreCase("hybrid") || first.equalsIgnoreCase("location flexible")) {
            return "";
        }
        return first;
    }

    private String slugify(String value) {
        if (value == null || value.isBlank()) return "";
        return value.toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", "-")
            .replaceAll("^-+|-+$", "");
    }

    private String encodeParam(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private String encodePathSegment(String value) {
        return URLEncoder.encode(value.toLowerCase(Locale.ROOT), StandardCharsets.UTF_8).replace("+", "%20");
    }

    private void collectSkills(JsonNode arrayNode, Map<String, String> skillMap) {
        if (arrayNode == null || !arrayNode.isArray()) return;
        for (JsonNode node : arrayNode) {
            String raw = node.asText("").trim();
            if (raw.length() < 2) continue;
            String normalized = raw.toLowerCase(Locale.ROOT);
            skillMap.putIfAbsent(normalized, raw);
            if (raw.contains("/")) {
                for (String part : raw.split("/")) {
                    String p = part.trim();
                    if (p.length() >= 2) {
                        skillMap.putIfAbsent(p.toLowerCase(Locale.ROOT), p);
                    }
                }
            }
        }
    }

    private List<String> extractRoleKeywords(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) return List.of();
        List<String> keywords = new ArrayList<>();
        for (String token : rawRole.toLowerCase(Locale.ROOT).split("[\\s/,&-]+")) {
            String clean = token.trim();
            if (clean.length() >= 2 && !GENERIC_ROLE_WORDS.contains(clean)) {
                keywords.add(clean);
            }
        }
        return keywords;
    }

    private boolean containsToken(String text, String term) {
        if (text == null || term == null || term.isBlank()) return false;
        Pattern p = Pattern.compile("(?<![a-z0-9+#.])" + Pattern.quote(term) + "(?![a-z0-9+#.])");
        return p.matcher(text).find();
    }

    private boolean contains(String field, String filter) {
        return field != null && field.toLowerCase(Locale.ROOT).contains(filter);
    }

    private User user(Principal principal) {
        return users.findByEmailIgnoreCase(principal.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }
}
