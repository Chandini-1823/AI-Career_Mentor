package com.aicareer.careermentor.auth;

import com.aicareer.careermentor.security.JwtService;
import com.aicareer.careermentor.user.User;
import com.aicareer.careermentor.user.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/auth")
public class AuthController {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    public AuthController(UserRepository users,PasswordEncoder encoder,JwtService jwt){this.users=users;this.encoder=encoder;this.jwt=jwt;}

    public record RegisterRequest(@NotBlank String fullName,@Email @NotBlank String email,@NotBlank String password,@NotBlank String confirmPassword,String phoneNumber,String collegeName,String degree,String branch,Integer graduationYear){}
    public record LoginRequest(@Email @NotBlank String email,@NotBlank String password){}

    @PostMapping("/register")
    public Map<String,Object> register(@Valid @RequestBody RegisterRequest r){
        if(!r.password().equals(r.confirmPassword())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Passwords do not match");
        if(users.existsByEmailIgnoreCase(r.email())) throw new ResponseStatusException(HttpStatus.CONFLICT,"Email is already registered");
        User u=new User(); u.setFullName(r.fullName()); u.setEmail(r.email().toLowerCase()); u.setPasswordHash(encoder.encode(r.password()));
        u.setPhoneNumber(r.phoneNumber()); u.setCollegeName(r.collegeName()); u.setDegree(r.degree()); u.setBranch(r.branch()); u.setGraduationYear(r.graduationYear());
        users.save(u);
        return Map.of("token",jwt.generate(u.getEmail(),u.getRole()),"user",Map.of("id",u.getId(),"email",u.getEmail(),"fullName",u.getFullName(),"role",u.getRole()));
    }

    @PostMapping("/login")
    public Map<String,Object> login(@Valid @RequestBody LoginRequest r){
        User u=users.findByEmailIgnoreCase(r.email()).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid credentials"));
        if(!encoder.matches(r.password(),u.getPasswordHash())) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid credentials");
        return Map.of("token",jwt.generate(u.getEmail(),u.getRole()),"user",Map.of("id",u.getId(),"email",u.getEmail(),"fullName",u.getFullName(),"role",u.getRole()));
    }
}
