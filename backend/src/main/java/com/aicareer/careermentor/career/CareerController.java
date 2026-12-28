package com.aicareer.careermentor.career;

import com.aicareer.careermentor.ai.GeminiService;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api")
public class CareerController {
    private final GeminiService gemini;
    public CareerController(GeminiService gemini){this.gemini=gemini;}

    @GetMapping("/roadmaps")
    public List<Map<String,Object>> roadmaps(){return List.of(Map.of("id",1,"title","Starter career roadmap","items",List.of(Map.of("id",11,"topic","Core fundamentals","completed",false))));}
    @PatchMapping("/roadmaps/items/{itemId}/status")
    public Map<String,Object> status(@PathVariable Long itemId,@RequestBody Map<String,Object> body){return Map.of("id",itemId,"completed",Boolean.TRUE.equals(body.get("completed")));}

    @PostMapping("/interview/generate")
    public Map<String,Object> interview(@RequestBody Map<String,Object> body){
        String role=body.getOrDefault("role","Software Developer").toString();
        String ai=gemini.generate("Generate 8 interview questions for "+role+" with difficulty and expectedAnswerPoints. Return JSON array.");
        if(ai.isBlank()) ai="[{\"question\":\"Explain an important project from your resume.\",\"difficulty\":\"Medium\",\"topic\":\"Resume\",\"expectedAnswerPoints\":[\"Context\",\"Your contribution\",\"Outcome\"]}]";
        return Map.of("role",role,"questions",ai);
    }
    @GetMapping("/interview/questions")
    public List<Map<String,Object>> questions(){return List.of(Map.of("id",1,"question","Explain an important project from your resume.","topic","Resume","difficulty","Medium"));}

    @PostMapping("/chat")
    public Map<String,Object> chat(@RequestBody Map<String,Object> body){
        String message=body.getOrDefault("message","").toString();
        String ai=gemini.generate("Answer this career guidance question for a student. Keep private user data out: "+message);
        if(ai.isBlank()) ai="Configure GEMINI_API_KEY to enable the AI career chatbot. General guidance: identify a target role, compare required skills, and build a small portfolio project.";
        return Map.of("response",ai);
    }
}
