package com.aicareer.careermentor.auth;

import com.aicareer.careermentor.security.JwtService;
import com.aicareer.careermentor.user.User;
import com.aicareer.careermentor.user.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final AuthenticationManager authManager;

    public AuthController(UserRepository users, PasswordEncoder encoder, JwtService jwt, AuthenticationManager authManager) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.authManager = authManager;
    }

    public record RegisterRequest(
        @NotBlank(message = "Full name is required") String fullName,
        @Email(message = "Please enter a valid email address") @NotBlank(message = "Email is required") String email,
        @NotBlank(message = "Password is required") @Size(min = 6, message = "Password must be at least 6 characters") String password,
        @NotBlank(message = "Please confirm your password") String confirmPassword,
        String phoneNumber,
        String collegeName,
        String degree,
        String branch,
        Integer graduationYear
    ) {}

    public record LoginRequest(
        @Email(message = "Please enter a valid email address") @NotBlank(message = "Email is required") String email,
        @NotBlank(message = "Password is required") String password
    ) {}

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("status", "ok");
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> register(@Valid @RequestBody RegisterRequest r) {
        String cleanName = r.fullName().trim();
        String cleanEmail = r.email().trim().toLowerCase(Locale.ROOT);
        if (cleanName.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Full name is required");
        }
        if (!r.password().equals(r.confirmPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords do not match");
        }
        if (users.existsByEmailIgnoreCase(cleanEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
        }
        User u = new User();
        u.setFullName(cleanName);
        u.setEmail(cleanEmail);
        u.setPasswordHash(encoder.encode(r.password()));
        u.setRole("STUDENT");
        u.setPhoneNumber(trimOrNull(r.phoneNumber()));
        u.setCollegeName(trimOrNull(r.collegeName()));
        u.setDegree(trimOrNull(r.degree()));
        u.setBranch(trimOrNull(r.branch()));
        u.setGraduationYear(r.graduationYear());
        users.save(u);
        return authPayload(u);
    }

    @PostMapping("/auth/login")
    public Map<String, Object> login(@Valid @RequestBody LoginRequest r) {
        String cleanEmail = r.email().trim().toLowerCase(Locale.ROOT);
        try {
            authManager.authenticate(new UsernamePasswordAuthenticationToken(cleanEmail, r.password()));
        } catch (AuthenticationException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        User u = users.findByEmailIgnoreCase(cleanEmail)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        return authPayload(u);
    }

    @GetMapping("/auth/me")
    public Map<String, Object> me(Principal principal) {
        User u = users.findByEmailIgnoreCase(principal.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        return userSummary(u);
    }

    private Map<String, Object> authPayload(User u) {
        String normalizedRole = normalizeRole(u.getRole());
        return Map.of(
            "token", jwt.generate(u.getEmail(), normalizedRole),
            "role", normalizedRole,
            "user", userSummary(u)
        );
    }

    private Map<String, Object> userSummary(User u) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("id", u.getId());
        summary.put("email", u.getEmail());
        summary.put("fullName", u.getFullName());
        summary.put("role", normalizeRole(u.getRole()));
        return summary;
    }

    private String normalizeRole(String raw) {
        if (raw == null || raw.isBlank()) return "STUDENT";
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if (upper.startsWith("ROLE_")) {
            upper = upper.substring(5);
        }
        return upper.isEmpty() ? "STUDENT" : upper;
    }

    private String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
