package com.aicareer.careermentor.ai;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AiStatusController {
    private final GeminiService gemini;

    public AiStatusController(GeminiService gemini) {
        this.gemini = gemini;
    }

    @GetMapping("/ai/status")
    public Map<String, Object> status() {
        return Map.of(
            "configured", gemini.isConfigured(),
            "provider", "Gemini",
            "model", gemini.isConfigured() ? gemini.getModel() : ""
        );
    }
}
