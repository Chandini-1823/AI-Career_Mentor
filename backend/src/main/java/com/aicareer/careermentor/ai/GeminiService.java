package com.aicareer.careermentor.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

@Service
public class GeminiService {
    private final String key;
    private final String model;
    private final ObjectMapper mapper = new ObjectMapper();
    private final RestTemplate restTemplate;

    public record AiResult(boolean success, String content, String error) {}

    public GeminiService(@Value("${app.gemini-api-key:}") String key,
                         @Value("${app.gemini-model:gemini-2.0-flash}") String model) {
        this.key = key == null ? "" : key.trim();
        this.model = model == null ? "" : model.trim();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(10).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(45).toMillis());
        this.restTemplate = new RestTemplate(factory);
    }

    public boolean isConfigured() {
        return !key.isBlank() && !model.isBlank();
    }

    public String getModel() {
        return model;
    }

    public String generate(String prompt) {
        return generateDetailed(prompt).content();
    }

    public String generateJson(String prompt) {
        return generateJsonDetailed(prompt).content();
    }

    public AiResult generateDetailed(String prompt) {
        return invokeGemini(prompt, false);
    }

    public AiResult generateJsonDetailed(String prompt) {
        String fullPrompt = prompt + "\nReturn only valid JSON. Do not include markdown fences or commentary.";
        AiResult result = invokeGemini(fullPrompt, true);
        if (!result.success()) {
            // Fallback attempt without responseMimeType in case a specific model rejects that field
            result = invokeGemini(fullPrompt, false);
        }
        if (!result.success()) {
            return result;
        }
        String parsed = extractValidJson(result.content());
        if (parsed.isBlank()) {
            return new AiResult(false, "", "Gemini returned malformed JSON");
        }
        return new AiResult(true, parsed, "");
    }

    @SuppressWarnings("rawtypes")
    private AiResult invokeGemini(String prompt, boolean jsonMode) {
        if (!isConfigured()) {
            return new AiResult(false, "", "Gemini AI is not configured (missing GEMINI_API_KEY or GEMINI_MODEL)");
        }
        try {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent?key=" + key;
            Map<String, Object> body = jsonMode
                ? Map.of(
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                    "generationConfig", Map.of("temperature", 0.2, "responseMimeType", "application/json")
                )
                : Map.of(
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                    "generationConfig", Map.of("temperature", 0.3)
                );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            ResponseEntity<Map> response = restTemplate.postForEntity(url, new HttpEntity<>(body, headers), Map.class);
            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                return new AiResult(false, "", "Gemini API returned an empty response");
            }
            Object candidatesObj = response.getBody().get("candidates");
            if (!(candidatesObj instanceof List<?> candidates) || candidates.isEmpty()) {
                return new AiResult(false, "", "Gemini API returned no candidates");
            }
            Object first = candidates.get(0);
            if (!(first instanceof Map<?, ?> candidateMap)) {
                return new AiResult(false, "", "Gemini API returned an unexpected candidate format");
            }
            Object contentObj = candidateMap.get("content");
            if (!(contentObj instanceof Map<?, ?> contentMap)) {
                return new AiResult(false, "", "Gemini API returned empty content");
            }
            Object partsObj = contentMap.get("parts");
            if (!(partsObj instanceof List<?> parts) || parts.isEmpty()) {
                return new AiResult(false, "", "Gemini API returned no content parts");
            }
            StringBuilder text = new StringBuilder();
            for (Object partObj : parts) {
                if (partObj instanceof Map<?, ?> partMap && partMap.get("text") != null) {
                    text.append(partMap.get("text").toString());
                }
            }
            String output = text.toString().trim();
            if (output.isEmpty()) {
                return new AiResult(false, "", "Gemini API returned blank text");
            }
            return new AiResult(true, output, "");
        } catch (HttpStatusCodeException ex) {
            int code = ex.getStatusCode().value();
            if (code == 401 || code == 403) {
                return new AiResult(false, "", "Gemini API authentication or permission failed (HTTP " + code + ")");
            }
            if (code == 429) {
                return new AiResult(false, "", "Gemini API rate limit or quota exceeded (HTTP 429)");
            }
            return new AiResult(false, "", "Gemini API error (HTTP " + code + ")");
        } catch (Exception ex) {
            return new AiResult(false, "", "Gemini AI service is currently unreachable");
        }
    }

    private String extractValidJson(String raw) {
        if (raw == null || raw.isBlank()) return "";
        String cleaned = raw.trim();
        if (cleaned.startsWith("```")) {
            int firstNewline = cleaned.indexOf('\n');
            int lastFence = cleaned.lastIndexOf("```");
            if (firstNewline >= 0 && lastFence > firstNewline) {
                cleaned = cleaned.substring(firstNewline + 1, lastFence).trim();
            }
        }
        try {
            JsonNode node = mapper.readTree(cleaned);
            return node.toString();
        } catch (Exception ignored) {
            int objStart = cleaned.indexOf('{');
            int arrStart = cleaned.indexOf('[');
            int start = (objStart >= 0 && arrStart >= 0) ? Math.min(objStart, arrStart) : Math.max(objStart, arrStart);
            int end = Math.max(cleaned.lastIndexOf('}'), cleaned.lastIndexOf(']'));
            if (start >= 0 && end > start) {
                String slice = cleaned.substring(start, end + 1);
                try {
                    JsonNode node = mapper.readTree(slice);
                    return node.toString();
                } catch (Exception ignored2) {
                    return "";
                }
            }
            return "";
        }
    }
}
