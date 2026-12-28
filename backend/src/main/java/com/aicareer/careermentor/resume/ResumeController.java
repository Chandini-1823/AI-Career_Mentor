package com.aicareer.careermentor.resume;

import com.aicareer.careermentor.user.User;
import com.aicareer.careermentor.user.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.security.Principal;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/resumes")
public class ResumeController {
    private static final long MAX_BYTES = 5L * 1024L * 1024L;
    private static final String PDF_MIME = "application/pdf";
    private static final String DOCX_MIME = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    private final ResumeRepository resumes;
    private final UserRepository users;
    private final String parserUrl;
    private final RestTemplate restTemplate;
    private final ObjectMapper mapper = new ObjectMapper();

    public ResumeController(ResumeRepository resumes,
                            UserRepository users,
                            @Value("${app.parser-url}") String parserUrl) {
        this.resumes = resumes;
        this.users = users;
        this.parserUrl = parserUrl;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(10).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(30).toMillis());
        this.restTemplate = new RestTemplate(factory);
    }

    @PostMapping("/upload")
    public Map<String, Object> upload(Principal principal, @RequestParam("file") MultipartFile file) {
        Resume saved = parseAndSave(principal, file);
        int chars = saved.getExtractedText() == null ? 0 : saved.getExtractedText().length();
        return Map.of(
            "id", saved.getId(),
            "filename", saved.getOriginalFilename(),
            "characters", chars,
            "uploadedAt", saved.getUploadedAt()
        );
    }

    public Resume parseAndSave(Principal principal, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please upload a non-empty PDF or DOCX resume");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Resume exceeds the 5 MB file size limit");
        }

        String safeName = sanitizeFilename(file.getOriginalFilename());
        String resolvedMime = resolveSupportedMime(file.getContentType(), safeName);
        if (resolvedMime == null) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Only PDF and DOCX resume files are supported");
        }

        try {
            byte[] bytes = file.getBytes();
            ByteArrayResource resource = new ByteArrayResource(bytes) {
                @Override
                public String getFilename() {
                    return safeName;
                }
            };
            HttpHeaders partHeaders = new HttpHeaders();
            partHeaders.setContentType(MediaType.parseMediaType(resolvedMime));
            HttpEntity<ByteArrayResource> filePart = new HttpEntity<>(resource, partHeaders);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", filePart);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);

            @SuppressWarnings("rawtypes")
            ResponseEntity<Map> response = restTemplate.postForEntity(
                parserUrl + "/parse",
                new HttpEntity<>(body, headers),
                Map.class
            );

            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null || response.getBody().get("text") == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Resume parser returned an empty response");
            }

            String extractedText = response.getBody().get("text").toString();
            User u = users.findByEmailIgnoreCase(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));

            Resume r = new Resume();
            r.setUser(u);
            r.setOriginalFilename(safeName);
            r.setExtractedText(extractedText);
            return resumes.save(r);
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (HttpStatusCodeException ex) {
            String detail = extractParserDetail(ex.getResponseBodyAsString());
            throw new ResponseStatusException(
                ex.getStatusCode(),
                detail.isBlank() ? "Resume parsing failed (" + ex.getStatusCode().value() + ")" : detail
            );
        } catch (ResourceAccessException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Resume parser service is unavailable");
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unable to process uploaded resume");
        }
    }

    @GetMapping
    public List<Map<String, Object>> all(Principal principal) {
        User u = users.findByEmailIgnoreCase(principal.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        return resumes.findByUserIdOrderByUploadedAtDesc(u.getId()).stream()
            .map(r -> {
                String text = r.getExtractedText() == null ? "" : r.getExtractedText();
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", r.getId());
                item.put("originalFilename", r.getOriginalFilename());
                item.put("filename", r.getOriginalFilename());
                item.put("characters", text.length());
                item.put("preview", text.length() > 260 ? text.substring(0, 260) + "..." : text);
                item.put("uploadedAt", r.getUploadedAt());
                return item;
            })
            .toList();
    }

    @GetMapping("/{id}")
    public Map<String, Object> one(Principal principal, @PathVariable Long id) {
        User u = users.findByEmailIgnoreCase(principal.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        Resume r = resumes.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"));
        if (!r.getUser().getId().equals(u.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this resume");
        }
        String text = r.getExtractedText() == null ? "" : r.getExtractedText();
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", r.getId());
        item.put("originalFilename", r.getOriginalFilename());
        item.put("filename", r.getOriginalFilename());
        item.put("extractedText", text);
        item.put("characters", text.length());
        item.put("uploadedAt", r.getUploadedAt());
        return item;
    }

    private String sanitizeFilename(String rawName) {
        if (rawName == null || rawName.isBlank()) return "resume.pdf";
        try {
            String base = Path.of(rawName).getFileName().toString().trim();
            return base.isEmpty() ? "resume.pdf" : base;
        } catch (Exception ex) {
            return "resume.pdf";
        }
    }

    private String resolveSupportedMime(String contentType, String filename) {
        String normalizedCt = contentType == null ? "" : contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
        String lowerName = filename.toLowerCase(Locale.ROOT);
        if (PDF_MIME.equals(normalizedCt) || "application/x-pdf".equals(normalizedCt)) {
            return PDF_MIME;
        }
        if (DOCX_MIME.equals(normalizedCt)) {
            return DOCX_MIME;
        }
        if (normalizedCt.isEmpty() || "application/octet-stream".equals(normalizedCt)) {
            if (lowerName.endsWith(".pdf")) return PDF_MIME;
            if (lowerName.endsWith(".docx")) return DOCX_MIME;
        }
        return null;
    }

    private String extractParserDetail(String body) {
        if (body == null || body.isBlank()) return "";
        try {
            JsonNode node = mapper.readTree(body);
            if (node.hasNonNull("detail")) {
                return node.get("detail").asText("");
            }
            if (node.hasNonNull("message")) {
                return node.get("message").asText("");
            }
        } catch (Exception ignored) {}
        return "";
    }
}
