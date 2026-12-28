package com.aicareer.careermentor.jobrole;

import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/job-roles")
public class JobRoleController {
    private final JobRoleRepository roles;
    public JobRoleController(JobRoleRepository roles){this.roles=roles;}
    @GetMapping public List<JobRole> all(){return roles.findByActiveTrue();}
    @GetMapping("/{id}") public JobRole one(@PathVariable Long id){return roles.findById(id).orElseThrow();}
}
