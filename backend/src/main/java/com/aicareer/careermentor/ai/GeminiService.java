package com.aicareer.careermentor.ai;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class GeminiService {
    private final String key;
    private final String model;
    public GeminiService(@Value("${app.gemini-api-key:}") String key,@Value("${app.gemini-model}") String model){this.key=key;this.model=model;}

    public String generate(String prompt){
        if(key==null || key.isBlank()) return "";
        try{
            String url="https://generativelanguage.googleapis.com/v1beta/models/"+model+":generateContent?key="+key;
            Map<String,Object> body=Map.of("contents",List.of(Map.of("parts",List.of(Map.of("text",prompt)))));
            HttpHeaders h=new HttpHeaders(); h.setContentType(MediaType.APPLICATION_JSON);
            ResponseEntity<Map> r=new RestTemplate().postForEntity(url,new HttpEntity<>(body,h),Map.class);
            Map candidates=(Map)((List)r.getBody().get("candidates")).get(0);
            Map content=(Map)candidates.get("content");
            Map part=(Map)((List)content.get("parts")).get(0);
            return part.get("text").toString();
        }catch(Exception e){return "";}
    }
}
