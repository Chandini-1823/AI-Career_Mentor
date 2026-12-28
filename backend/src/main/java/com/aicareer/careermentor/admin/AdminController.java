package com.aicareer.careermentor.admin;

import com.aicareer.careermentor.jobrole.JobRole;
import com.aicareer.careermentor.jobrole.JobRoleRepository;
import com.aicareer.careermentor.user.UserRepository;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/admin")
public class AdminController {
    private final UserRepository users;
    private final JobRoleRepository roles;
    public AdminController(UserRepository users,JobRoleRepository roles){this.users=users;this.roles=roles;}
    @GetMapping("/dashboard")
    public Map<String,Object> dashboard(){return Map.of("students",users.count(),"roles",roles.count());}
    @GetMapping("/students")
    public Object students(){return users.findAll();}
    @PostMapping("/roles")
    public JobRole createRole(@RequestBody Map<String,Object> body){
        JobRole role=new JobRole(body.get("name").toString(),body.getOrDefault("description","").toString());
        role.setActive(!Boolean.FALSE.equals(body.get("active")));
        return roles.save(role);
    }
}
