package com.aicareer.careermentor.resume;

import com.aicareer.careermentor.user.User;
import com.aicareer.careermentor.user.UserRepository;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/resumes")
public class ResumeController {
    private final ResumeRepository resumes;
    private final UserRepository users;
    private final String parserUrl;

    public ResumeController(ResumeRepository resumes,UserRepository users,@Value("${app.parser-url}") String parserUrl){
        this.resumes=resumes; this.users=users; this.parserUrl=parserUrl;
    }

    @PostMapping("/upload")
    public Map<String,Object> upload(Principal principal,@RequestParam("file") MultipartFile file){
        if(file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Resume is empty");
        if(file.getSize()>5*1024*1024) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Resume exceeds 5 MB");
        String ct=file.getContentType();
        if(!("application/pdf".equals(ct)||"application/vnd.openxmlformats-officedocument.wordprocessingml.document".equals(ct)))
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,"Only PDF and DOCX are supported");
        try {
            ByteArrayResource resource=new ByteArrayResource(file.getBytes()){ @Override public String getFilename(){return file.getOriginalFilename();}};
            MultiValueMap<String,Object> body=new LinkedMultiValueMap<>();
            body.add("file",resource);
            HttpHeaders headers=new HttpHeaders(); headers.setContentType(MediaType.MULTIPART_FORM_DATA);
            ResponseEntity<Map> response=new RestTemplate().postForEntity(parserUrl+"/parse",new HttpEntity<>(body,headers),Map.class);
            if(!response.getStatusCode().is2xxSuccessful() || response.getBody()==null) throw new RuntimeException("Parser request failed");
            User u=users.findByEmailIgnoreCase(principal.getName()).orElseThrow();
            Resume r=new Resume(); r.setUser(u); r.setOriginalFilename(file.getOriginalFilename()); r.setExtractedText(response.getBody().get("text").toString());
            resumes.save(r);
            return Map.of("id",r.getId(),"filename",r.getOriginalFilename(),"characters",response.getBody().get("characters"));
        } catch(org.springframework.web.server.ResponseStatusException e){throw e;}
        catch(Exception e){throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Resume parser unavailable: "+e.getMessage());}
    }

    @GetMapping public List<Resume> all(Principal principal){
        User u=users.findByEmailIgnoreCase(principal.getName()).orElseThrow();
        return resumes.findByUserIdOrderByUploadedAtDesc(u.getId());
    }

    @GetMapping("/{id}") public Resume one(Principal principal,@PathVariable Long id){
        User u=users.findByEmailIgnoreCase(principal.getName()).orElseThrow();
        Resume r=resumes.findById(id).orElseThrow();
        if(!r.getUser().getId().equals(u.getId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return r;
    }
}
