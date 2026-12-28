package com.aicareer.careermentor.resume;

import com.aicareer.careermentor.ai.GeminiService;
import com.aicareer.careermentor.user.User;
import com.aicareer.careermentor.user.UserRepository;
import java.security.Principal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api")
public class AnalysisController {
    private final ResumeRepository resumes;
    private final ResumeAnalysisRepository analyses;
    private final UserRepository users;
    private final GeminiService gemini;
    public AnalysisController(ResumeRepository resumes,ResumeAnalysisRepository analyses,UserRepository users,GeminiService gemini){this.resumes=resumes;this.analyses=analyses;this.users=users;this.gemini=gemini;}

    @PostMapping("/analysis/{resumeId}")
    public ResumeAnalysis analyze(Principal p,@PathVariable Long resumeId,@RequestParam(defaultValue="Full Stack Developer") String role){
        User u=user(p); Resume r=resumes.findById(resumeId).orElseThrow();
        if(!r.getUser().getId().equals(u.getId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        String prompt="Analyze this resume for target role "+role+". Return valid JSON only with keys resumeSummary, candidateSkills, requiredSkills, matchingSkills, missingSkills, improvementSkills, matchPercentage, roadmap, interviewTopics.";
        String ai=gemini.generate(prompt+"\\nResume:\\n"+r.getExtractedText());
        if(ai.isBlank()) ai=fallback(role,r.getExtractedText());
        ResumeAnalysis a=new ResumeAnalysis(); a.setResume(r); a.setUser(u); a.setTargetRole(role); a.setResultJson(ai); analyses.save(a); return a;
    }

    @GetMapping("/analysis/{id}")
    public ResumeAnalysis get(Principal p,@PathVariable Long id){
        ResumeAnalysis a=analyses.findById(id).orElseThrow();
        if(!a.getUser().getId().equals(user(p).getId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return a;
    }

    private User user(Principal p){return users.findByEmailIgnoreCase(p.getName()).orElseThrow();}
    private String fallback(String role,String text){
        Set<String> known=Set.of("java","python","sql","html","css","javascript","spring boot","git","react","rest");
        String lower=text.toLowerCase();
        List<String> candidate=known.stream().filter(lower::contains).sorted().toList();
        List<String> required=role.toLowerCase().contains("java")?List.of("Core Java","OOP","Collections","SQL","JDBC","Spring Boot","REST APIs","Git"):List.of("HTML","CSS","JavaScript","Git","REST APIs","SQL","React");
        List<String> matching=required.stream().filter(s->candidate.stream().anyMatch(c->s.toLowerCase().contains(c)||c.contains(s.toLowerCase()))).toList();
        List<String> missing=required.stream().filter(s->matching.stream().noneMatch(s::equals)).toList();
        int percentage=required.isEmpty()?0:(int)Math.round(matching.size()*100.0/required.size());
        return "{\"resumeSummary\":\"Rule-based fallback analysis because Gemini is not configured.\",\"candidateSkills\":"+quoteList(candidate)+",\"requiredSkills\":"+quoteList(required)+",\"matchingSkills\":"+quoteList(matching)+",\"missingSkills\":"+quoteList(missing)+",\"improvementSkills\":[],\"matchPercentage\":"+percentage+",\"roadmap\":[{\"phase\":\"Foundation\",\"topic\":\"Start with highest-priority missing skills\",\"description\":\"Follow structured practice and build evidence.\"}],\"interviewTopics\":[\"Resume projects\",\"Role fundamentals\"]}";
    }
    private String quoteList(List<?> items){return "[\""+String.join("\",\"",items.stream().map(Object::toString).toList())+"\"]";}
}
