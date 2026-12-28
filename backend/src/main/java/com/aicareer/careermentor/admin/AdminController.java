package com.aicareer.careermentor.admin;

import com.aicareer.careermentor.jobrole.JobRole;
import com.aicareer.careermentor.jobrole.JobRoleRepository;
import com.aicareer.careermentor.opportunity.JobOpportunity;
import com.aicareer.careermentor.opportunity.JobOpportunityRepository;
import com.aicareer.careermentor.opportunity.SavedOpportunityRepository;
import com.aicareer.careermentor.resource.LearningResource;
import com.aicareer.careermentor.resource.LearningResourceRepository;
import com.aicareer.careermentor.resume.ResumeAnalysis;
import com.aicareer.careermentor.resume.ResumeAnalysisRepository;
import com.aicareer.careermentor.resume.ResumeRepository;
import com.aicareer.careermentor.roadmap.RoadmapRepository;
import com.aicareer.careermentor.skill.Skill;
import com.aicareer.careermentor.skill.SkillRepository;
import com.aicareer.careermentor.user.User;
import com.aicareer.careermentor.user.UserRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final UserRepository users;
    private final JobRoleRepository roles;
    private final SkillRepository skills;
    private final LearningResourceRepository resources;
    private final JobOpportunityRepository opportunities;
    private final SavedOpportunityRepository savedOpportunities;
    private final ResumeRepository resumes;
    private final ResumeAnalysisRepository analyses;
    private final RoadmapRepository roadmaps;

    public AdminController(UserRepository users,
                           JobRoleRepository roles,
                           SkillRepository skills,
                           LearningResourceRepository resources,
                           JobOpportunityRepository opportunities,
                           SavedOpportunityRepository savedOpportunities,
                           ResumeRepository resumes,
                           ResumeAnalysisRepository analyses,
                           RoadmapRepository roadmaps) {
        this.users = users;
        this.roles = roles;
        this.skills = skills;
        this.resources = resources;
        this.opportunities = opportunities;
        this.savedOpportunities = savedOpportunities;
        this.resumes = resumes;
        this.analyses = analyses;
        this.roadmaps = roadmaps;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("students", users.countByRoleIgnoreCase("STUDENT"));
        stats.put("admins", users.countByRoleIgnoreCase("ADMIN"));
        stats.put("roles", roles.count());
        stats.put("activeRoles", roles.countByActiveTrue());
        stats.put("skills", skills.count());
        stats.put("resources", resources.count());
        stats.put("opportunities", opportunities.count());
        stats.put("activeOpportunities", opportunities.countByActiveTrue());
        stats.put("resumes", resumes.countByUserRole("STUDENT"));
        stats.put("analyses", analyses.countByUserRole("STUDENT"));
        stats.put("roadmaps", roadmaps.countByStudentRole("STUDENT"));
        return stats;
    }

    @GetMapping("/students")
    public List<Map<String, Object>> students() {
        return users.findByRoleIgnoreCaseOrderByCreatedAtDesc("STUDENT").stream()
            .map(this::studentSummary)
            .toList();
    }

    @GetMapping("/roles")
    public List<JobRole> roleList() {
        return roles.findAll();
    }

    @PostMapping("/roles")
    @ResponseStatus(HttpStatus.CREATED)
    public JobRole createRole(@RequestBody Map<String, Object> body) {
        String name = requiredText(body, "name", "Role name is required");
        if (roles.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Role already exists");
        }
        JobRole r = new JobRole(name, optionalText(body.get("description"), 2000));
        if (body.containsKey("active")) {
            r.setActive(Boolean.parseBoolean(Objects.toString(body.get("active"), "true")));
        }
        return roles.save(r);
    }

    @PutMapping("/roles/{id}")
    public JobRole updateRole(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        JobRole r = roles.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Role not found"));
        if (body.containsKey("name")) {
            r.setName(requiredText(body, "name", "Role name cannot be empty"));
        }
        if (body.containsKey("description")) {
            r.setDescription(optionalText(body.get("description"), 2000));
        }
        if (body.containsKey("active")) {
            r.setActive(Boolean.parseBoolean(Objects.toString(body.get("active"), "true")));
        }
        return roles.save(r);
    }

    @DeleteMapping("/roles/{id}")
    public Map<String, Object> deleteRole(@PathVariable Long id) {
        if (!roles.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Role not found");
        }
        roles.deleteById(id);
        return Map.of("deleted", true, "id", id);
    }

    @GetMapping("/skills")
    public List<Skill> skillList() {
        return skills.findAll();
    }

    @PostMapping("/skills")
    @ResponseStatus(HttpStatus.CREATED)
    public Skill createSkill(@RequestBody Map<String, Object> body) {
        String name = requiredText(body, "name", "Skill name is required");
        if (skills.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Skill already exists");
        }
        Skill s = new Skill();
        s.setName(name);
        if (body.containsKey("active")) {
            s.setActive(Boolean.parseBoolean(Objects.toString(body.get("active"), "true")));
        }
        return skills.save(s);
    }

    @PutMapping("/skills/{id}")
    public Skill updateSkill(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Skill s = skills.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Skill not found"));
        if (body.containsKey("name")) {
            s.setName(requiredText(body, "name", "Skill name cannot be empty"));
        }
        if (body.containsKey("active")) {
            s.setActive(Boolean.parseBoolean(Objects.toString(body.get("active"), "true")));
        }
        return skills.save(s);
    }

    @DeleteMapping("/skills/{id}")
    public Map<String, Object> deleteSkill(@PathVariable Long id) {
        if (!skills.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Skill not found");
        }
        skills.deleteById(id);
        return Map.of("deleted", true, "id", id);
    }

    @GetMapping("/resources")
    public List<LearningResource> resourceList() {
        return resources.findAll();
    }

    @PostMapping("/resources")
    @ResponseStatus(HttpStatus.CREATED)
    public LearningResource createResource(@RequestBody Map<String, Object> body) {
        LearningResource r = new LearningResource();
        r.setTitle(requiredText(body, "title", "Resource title is required"));
        r.setProvider(optionalText(body.get("provider"), 255));
        r.setUrl(optionalText(body.get("url"), 255));
        r.setSkill(optionalText(body.get("skill"), 255));
        if (body.containsKey("active")) {
            r.setActive(Boolean.parseBoolean(Objects.toString(body.get("active"), "true")));
        }
        return resources.save(r);
    }

    @PutMapping("/resources/{id}")
    public LearningResource updateResource(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        LearningResource r = resources.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Learning resource not found"));
        if (body.containsKey("title")) {
            r.setTitle(requiredText(body, "title", "Resource title cannot be empty"));
        }
        if (body.containsKey("provider")) r.setProvider(optionalText(body.get("provider"), 255));
        if (body.containsKey("url")) r.setUrl(optionalText(body.get("url"), 255));
        if (body.containsKey("skill")) r.setSkill(optionalText(body.get("skill"), 255));
        if (body.containsKey("active")) r.setActive(Boolean.parseBoolean(Objects.toString(body.get("active"), "true")));
        return resources.save(r);
    }

    @DeleteMapping("/resources/{id}")
    public Map<String, Object> deleteResource(@PathVariable Long id) {
        if (!resources.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Learning resource not found");
        }
        resources.deleteById(id);
        return Map.of("deleted", true, "id", id);
    }

    @GetMapping("/opportunities")
    public List<JobOpportunity> opportunityList() {
        return opportunities.findAll();
    }

    @PostMapping("/opportunities")
    @ResponseStatus(HttpStatus.CREATED)
    public JobOpportunity createOpportunity(@RequestBody Map<String, Object> body) {
        JobOpportunity o = new JobOpportunity();
        applyOpportunity(o, body, true);
        return opportunities.save(o);
    }

    @PutMapping("/opportunities/{id}")
    public JobOpportunity updateOpportunity(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        JobOpportunity o = opportunities.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Opportunity not found"));
        applyOpportunity(o, body, false);
        return opportunities.save(o);
    }

    @DeleteMapping("/opportunities/{id}")
    @Transactional
    public Map<String, Object> deleteOpportunity(@PathVariable Long id) {
        if (!opportunities.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Opportunity not found");
        }
        savedOpportunities.deleteByOpportunityId(id);
        opportunities.deleteById(id);
        return Map.of("deleted", true, "id", id);
    }

    private void applyOpportunity(JobOpportunity o, Map<String, Object> body, boolean creating) {
        if (creating || body.containsKey("title")) {
            o.setTitle(requiredText(body, "title", "Opportunity title is required"));
        }
        if (creating || body.containsKey("company")) {
            String company = optionalText(body.get("company"), 255);
            if (creating && company.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Company name is required");
            }
            o.setCompany(company);
        }
        if (body.containsKey("location")) {
            o.setLocation(optionalText(body.get("location"), 255));
        }
        if (creating || body.containsKey("typeName")) {
            String type = optionalText(body.get("typeName"), 50);
            o.setTypeName(type.isBlank() ? "Job" : type);
        }
        if (body.containsKey("description")) {
            o.setDescription(optionalText(body.get("description"), 2000));
        }
        if (body.containsKey("active")) {
            o.setActive(Boolean.parseBoolean(Objects.toString(body.get("active"), "true")));
        }
    }

    private Map<String, Object> studentSummary(User u) {
        String latestRole = analyses.findByUserIdOrderByIdDesc(u.getId()).stream()
            .findFirst()
            .map(ResumeAnalysis::getTargetRole)
            .orElse("");
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", u.getId());
        row.put("fullName", Objects.toString(u.getFullName(), ""));
        row.put("email", Objects.toString(u.getEmail(), ""));
        row.put("phoneNumber", Objects.toString(u.getPhoneNumber(), ""));
        row.put("collegeName", Objects.toString(u.getCollegeName(), ""));
        row.put("degree", Objects.toString(u.getDegree(), ""));
        row.put("branch", Objects.toString(u.getBranch(), ""));
        row.put("graduationYear", u.getGraduationYear());
        row.put("createdAt", u.getCreatedAt());
        row.put("resumesCount", resumes.countByUserId(u.getId()));
        row.put("analysesCount", analyses.countByUserId(u.getId()));
        row.put("roadmapsCount", roadmaps.countByStudentId(u.getId()));
        row.put("latestTargetRole", Objects.toString(latestRole, ""));
        return row;
    }

    private String requiredText(Map<String, Object> body, String key, String errorMsg) {
        if (body == null || body.get(key) == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, errorMsg);
        }
        String value = body.get(key).toString().trim();
        if (value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, errorMsg);
        }
        return value;
    }

    private String optionalText(Object val, int maxLen) {
        if (val == null) return "";
        String trimmed = val.toString().trim();
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }
}
