package com.aicareer.careermentor.profile;

import com.aicareer.careermentor.user.User;
import com.aicareer.careermentor.user.UserRepository;
import java.security.Principal;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/profile")
public class ProfileController {
    private final UserRepository users;
    public ProfileController(UserRepository users){this.users=users;}
    @GetMapping public Map<String,Object> get(Principal principal){return view(user(principal));}
    @PutMapping public Map<String,Object> update(Principal principal,@RequestBody Map<String,Object> body){
        User u=user(principal);
        if(body.get("fullName")!=null) u.setFullName(body.get("fullName").toString());
        if(body.get("phoneNumber")!=null) u.setPhoneNumber(body.get("phoneNumber").toString());
        if(body.get("collegeName")!=null) u.setCollegeName(body.get("collegeName").toString());
        if(body.get("degree")!=null) u.setDegree(body.get("degree").toString());
        if(body.get("branch")!=null) u.setBranch(body.get("branch").toString());
        if(body.get("graduationYear")!=null) u.setGraduationYear(Integer.valueOf(body.get("graduationYear").toString()));
        return view(users.save(u));
    }
    private User user(Principal p){return users.findByEmailIgnoreCase(p.getName()).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED));}
    private Map<String,Object> view(User u){return Map.of("id",u.getId(),"fullName",u.getFullName(),"email",u.getEmail(),"role",u.getRole(),"phoneNumber",u.getPhoneNumber()==null?"":u.getPhoneNumber(),"collegeName",u.getCollegeName()==null?"":u.getCollegeName(),"degree",u.getDegree()==null?"":u.getDegree(),"branch",u.getBranch()==null?"":u.getBranch(),"graduationYear",u.getGraduationYear()==null?0:u.getGraduationYear());}
}
