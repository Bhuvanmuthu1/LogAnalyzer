package com.bhuvan.loganalyzer.service;

import com.bhuvan.loganalyzer.model.ExceptionGuide;
import com.bhuvan.loganalyzer.model.SourceReference;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class GroqGuideService {
    private static final String API_URL = "https://api.groq.com/openai/v1/chat/completions";
    private static final String DEFAULT_MODEL = "llama-3.3-70b-versatile";
    private static final int MAX_BLOCK_CHARS = 4000;
    private static final int MAX_REFERENCES = 6;

    private final String apiKey;
    private final String model;
    private final HttpClient httpClient;

    public GroqGuideService() {
        this.apiKey = readConfig("GROQ_API_KEY", "groq.api.key");
        String configuredModel = readConfig("GROQ_MODEL", "groq.model");
        this.model = configuredModel == null || configuredModel.isBlank() ? DEFAULT_MODEL : configuredModel;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    public ExceptionGuide generateGuide(String signature, String summary, String rawBlock,
            List<SourceReference> references) {
        if (!isConfigured()) {
            return null;
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(API_URL))
                    .timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(buildRequestBody(signature, summary, rawBlock, references)))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                return null;
            }

            JSONObject responseJson = new JSONObject(response.body());
            JSONArray choices = responseJson.optJSONArray("choices");
            if (choices == null || choices.isEmpty()) {
                return null;
            }

            JSONObject message = choices.getJSONObject(0).optJSONObject("message");
            if (message == null) {
                return null;
            }

            String content = message.optString("content", "").trim();
            if (content.isEmpty()) {
                return null;
            }

            return toGuide(new JSONObject(content), signature);
        } catch (IOException | InterruptedException | RuntimeException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return null;
        }
    }

    private String buildRequestBody(String signature, String summary, String rawBlock, List<SourceReference> references) {
        JSONObject payload = new JSONObject();
        payload.put("model", model);
        payload.put("temperature", 0.2);
        payload.put("response_format", new JSONObject().put("type", "json_object"));

        JSONArray messages = new JSONArray();
        messages.put(new JSONObject()
                .put("role", "system")
                .put("content",
                        "You are a senior Java production support engineer. "
                                + "Return only JSON with keys: exceptionType, whatWasWrong, howFixed, "
                                + "possibleCauses, bestPractices, servletCode, serviceCode, daoCode, loggerCode. "
                                + "possibleCauses and bestPractices must be arrays of short strings. "
                                + "Code fields must be concise Java examples. Do not wrap the JSON in markdown."));
        messages.put(new JSONObject()
                .put("role", "user")
                .put("content", buildPrompt(signature, summary, rawBlock, references)));
        payload.put("messages", messages);
        return payload.toString();
    }

    private String buildPrompt(String signature, String summary, String rawBlock, List<SourceReference> references) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("Generate a practical fix guide for this Java log failure.\n");
        prompt.append("Exception signature: ").append(signature).append('\n');
        prompt.append("Summary: ").append(summary).append('\n');
        prompt.append("Log block:\n").append(truncate(rawBlock)).append('\n');
        prompt.append("Extracted source references:\n").append(formatReferences(references)).append('\n');
        prompt.append("The answer must be specific to the observed failure. ");
        prompt.append("If the exact root cause is uncertain, say that clearly and provide the most likely causes first.");
        return prompt.toString();
    }

    private String formatReferences(List<SourceReference> references) {
        if (references == null || references.isEmpty()) {
            return "No stack frames extracted.";
        }

        StringBuilder builder = new StringBuilder();
        int limit = Math.min(references.size(), MAX_REFERENCES);
        for (int index = 0; index < limit; index++) {
            JSONObject refJson = references.get(index).toJson();
            builder.append("- ")
                    .append(refJson.optString("className", "UnknownClass"))
                    .append(" | ")
                    .append(refJson.optString("fileName", "UnknownFile"));
            if (!refJson.isNull("lineNumber")) {
                builder.append(':').append(refJson.getInt("lineNumber"));
            }
            builder.append('\n');
        }
        return builder.toString().trim();
    }

    private String truncate(String rawBlock) {
        if (rawBlock == null) {
            return "";
        }
        return rawBlock.length() <= MAX_BLOCK_CHARS ? rawBlock : rawBlock.substring(0, MAX_BLOCK_CHARS);
    }

    private ExceptionGuide toGuide(JSONObject json, String fallbackType) {
        List<String> possibleCauses = toStringList(json.optJSONArray("possibleCauses"));
        List<String> bestPractices = toStringList(json.optJSONArray("bestPractices"));

        return new ExceptionGuide(
                json.optString("exceptionType", fallbackType),
                "AI-generated guide",
                json.optString("whatWasWrong", "The log indicates a runtime failure that needs deeper inspection."),
                json.optString("howFixed", "Review the stack trace, validate inputs, and harden the failing layer."),
                possibleCauses,
                bestPractices,
                json.optString("servletCode", "// No servlet-specific fix generated."),
                json.optString("serviceCode", "// No service-specific fix generated."),
                json.optString("daoCode", "// No DAO-specific fix generated."),
                json.optString("loggerCode", "// No logging improvement generated."));
    }

    private List<String> toStringList(JSONArray array) {
        List<String> items = new ArrayList<>();
        if (array == null) {
            return items;
        }

        for (int index = 0; index < array.length(); index++) {
            String value = array.optString(index, "").trim();
            if (!value.isEmpty()) {
                items.add(value);
            }
        }
        return items;
    }

    private String readConfig(String envKey, String propertyKey) {
        String propertyValue = System.getProperty(propertyKey);
        if (propertyValue != null && !propertyValue.isBlank()) {
            return propertyValue;
        }

        String envValue = System.getenv(envKey);
        return envValue == null || envValue.isBlank() ? null : envValue;
    }
}
