package com.aicareer.careermentor.opportunity;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/opportunities")
public class OpportunityController {
    private final JobOpportunityRepository opportunities;
    public OpportunityController(JobOpportunityRepository opportunities){this.opportunities=opportunities;}
    @GetMapping public List<JobOpportunity> all(){return opportunities.findByActiveTrue();}
    @PostMapping("/{id}/save") public Map<String,Object> save(@PathVariable Long id){opportunities.findById(id).orElseThrow();return Map.of("saved",true,"opportunityId",id);}
}
