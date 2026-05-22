package com.lawyer.translator.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lawyer.translator.model.AnalysisResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;

@Service
public class GeminiService {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Value("${gemini.api.key:}")
    private String defaultApiKey;

    public GeminiService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(60))
                .build();
    }

    public AnalysisResult analyzeDocument(String extractedText, byte[] fileBytes, String filename, String mimeType, String customApiKey, String targetLanguage) throws Exception {
        String apiKey = (customApiKey != null && !customApiKey.trim().isEmpty()) ? customApiKey : defaultApiKey;
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IllegalArgumentException("Gemini API key is missing. Please configure it in application.properties or enter it in the settings panel.");
        }

        // Determine if we should send text or use multimodal upload (for images or scanned PDFs with no text)
        boolean isMultimodal = (extractedText == null || extractedText.trim().isEmpty()) && fileBytes != null && fileBytes.length > 0;
        
        String prompt = buildSystemPrompt(targetLanguage);

        // Build the request body for Gemini API
        Map<String, Object> requestBody = new HashMap<>();
        
        List<Map<String, Object>> contents = new ArrayList<>();
        Map<String, Object> content = new HashMap<>();
        List<Map<String, Object>> parts = new ArrayList<>();

        // Part 1: The Prompt
        Map<String, Object> promptPart = new HashMap<>();
        if (isMultimodal) {
            promptPart.put("text", prompt + "\n\nAnalyze the attached document and perform OCR and translation.");
        } else {
            promptPart.put("text", prompt + "\n\nHere is the legal document content:\n\n" + extractedText);
        }
        parts.add(promptPart);

        // Part 2: Inline file bytes (if multimodal)
        if (isMultimodal) {
            Map<String, Object> filePart = new HashMap<>();
            Map<String, Object> inlineData = new HashMap<>();
            
            String detectedMimeType = getMimeType(filename, mimeType);
            String base64Data = Base64.getEncoder().encodeToString(fileBytes);
            
            inlineData.put("mimeType", detectedMimeType);
            inlineData.put("data", base64Data);
            filePart.put("inlineData", inlineData);
            parts.add(filePart);
        }

        content.put("parts", parts);
        contents.add(content);
        requestBody.put("contents", contents);

        // Configure JSON response formatting
        Map<String, Object> generationConfig = new HashMap<>();
        generationConfig.put("responseMimeType", "application/json");
        
        // Define JSON schema to enforce correct object structure
        Map<String, Object> responseSchema = new HashMap<>();
        responseSchema.put("type", "OBJECT");
        
        Map<String, Object> properties = new LinkedHashMap<>();
        
        properties.put("summary", Map.of("type", "STRING", "description", "Simple, jargon-free summary in the requested language."));
        
        properties.put("keyFacts", Map.of(
            "type", "ARRAY", 
            "items", Map.of("type", "STRING"), 
            "description", "Key facts list in the requested language."
        ));
        
        Map<String, Object> outcomeSchema = new LinkedHashMap<>();
        outcomeSchema.put("type", "OBJECT");
        outcomeSchema.put("properties", Map.of(
            "bailStatus", Map.of("type", "STRING", "description", "Bail prediction or status (e.g., 'Granted', 'Rejected', 'Not Applicable')."),
            "appealStatus", Map.of("type", "STRING", "description", "Appeal prediction or status (e.g., 'Accepted', 'Rejected', 'Not Applicable')."),
            "penalty", Map.of("type", "STRING", "description", "Any fine, imprisonment duration, or specific penalty (e.g., '$500 Fine', 'Not Applicable')."),
            "finalVerdict", Map.of("type", "STRING", "description", "Outcome, ruling or final conclusion in the requested language.")
        ));
        outcomeSchema.put("required", List.of("bailStatus", "appealStatus", "penalty", "finalVerdict"));
        properties.put("outcome", outcomeSchema);
        
        Map<String, Object> jargonTermSchema = new LinkedHashMap<>();
        jargonTermSchema.put("type", "OBJECT");
        jargonTermSchema.put("properties", Map.of(
            "term", Map.of("type", "STRING", "description", "The original legal term from the document."),
            "definition", Map.of("type", "STRING", "description", "Simplified explanation in the requested language.")
        ));
        jargonTermSchema.put("required", List.of("term", "definition"));
        
        properties.put("jargonBuster", Map.of(
            "type", "ARRAY",
            "items", jargonTermSchema,
            "description", "Glossary mapping legal terms to simple explanations."
        ));

        Map<String, Object> metadataSchema = new LinkedHashMap<>();
        metadataSchema.put("type", "OBJECT");
        metadataSchema.put("properties", Map.of(
            "caseNumber", Map.of("type", "STRING", "description", "The case number, docket, or filing ID. Use 'Not Specified' if missing."),
            "judgeName", Map.of("type", "STRING", "description", "The judge or judicial officers. Use 'Not Specified' if missing."),
            "courtName", Map.of("type", "STRING", "description", "The court where the matter was heard. Use 'Not Specified' if missing."),
            "petitioner", Map.of("type", "STRING", "description", "The petitioner, plaintiff, or appellant. Use 'Not Specified' if missing."),
            "respondent", Map.of("type", "STRING", "description", "The respondent, defendant, or appellee. Use 'Not Specified' if missing."),
            "importantDates", Map.of("type", "ARRAY", "items", Map.of("type", "STRING"), "description", "Key dates mentioned (e.g. filing, decision, hearings)."),
            "sectionsArticles", Map.of("type", "ARRAY", "items", Map.of("type", "STRING"), "description", "Specific sections, articles, or statutory rules cited or used (e.g., 'Section 302 IPC', 'Article 21').")
        ));
        metadataSchema.put("required", List.of("caseNumber", "judgeName", "courtName", "petitioner", "respondent", "importantDates", "sectionsArticles"));
        properties.put("metadata", metadataSchema);
        
        Map<String, Object> riskAnalysisSchema = new LinkedHashMap<>();
        riskAnalysisSchema.put("type", "OBJECT");
        riskAnalysisSchema.put("properties", Map.of(
            "weakArguments", Map.of("type", "ARRAY", "items", Map.of("type", "STRING"), "description", "List of weak arguments, logical flaws, or vulnerabilities found in the document."),
            "missingEvidence", Map.of("type", "ARRAY", "items", Map.of("type", "STRING"), "description", "List of vital evidence that is missing or not provided in the document."),
            "riskySections", Map.of("type", "ARRAY", "items", Map.of("type", "STRING"), "description", "List of risky clauses, ambiguous sections, or high-risk legal exposures.")
        ));
        riskAnalysisSchema.put("required", List.of("weakArguments", "missingEvidence", "riskySections"));
        properties.put("riskAnalysis", riskAnalysisSchema);
        
        responseSchema.put("properties", properties);
        responseSchema.put("required", List.of("summary", "keyFacts", "outcome", "jargonBuster", "metadata", "riskAnalysis"));
        
        generationConfig.put("responseSchema", responseSchema);
        requestBody.put("generationConfig", generationConfig);

        String jsonRequest = objectMapper.writeValueAsString(requestBody);

        // Execute API request (using gemini-2.5-flash as it supports responseSchema and multimodal input)
        String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=" + apiKey;
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonRequest))
                .timeout(Duration.ofSeconds(120))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            String errorMsg = response.body();
            try {
                JsonNode errorNode = objectMapper.readTree(errorMsg);
                if (errorNode.has("error") && errorNode.get("error").has("message")) {
                    errorMsg = errorNode.get("error").get("message").asText();
                }
            } catch (Exception ignored) {}
            throw new IOException("Gemini API error (Status " + response.statusCode() + "): " + errorMsg);
        }

        // Parse response
        JsonNode root = objectMapper.readTree(response.body());
        JsonNode candidates = root.path("candidates");
        if (candidates.isMissingNode() || !candidates.isArray() || candidates.isEmpty()) {
            throw new IOException("Failed to generate content: No candidates returned by Gemini API.");
        }
        
        String textResponse = candidates.get(0)
                .path("content")
                .path("parts")
                .get(0)
                .path("text")
                .asText();

        // Deserialize standard JSON result
        AnalysisResult result = objectMapper.readValue(textResponse, AnalysisResult.class);
        
        // Return analysis results containing the original extracted text if available
        String originalTextDisplay = extractedText;
        if (isMultimodal) {
            originalTextDisplay = "[OCR Text Extracted Directly by Gemini Multimodal Model]";
        }
        
        return new AnalysisResult(
                result.summary(),
                result.keyFacts(),
                result.outcome(),
                result.jargonBuster(),
                result.metadata(),
                result.riskAnalysis(),
                originalTextDisplay
        );
    }

    private String buildSystemPrompt(String targetLanguage) {
        String lang = (targetLanguage != null && !targetLanguage.trim().isEmpty()) ? targetLanguage : "English";
        return "You are an expert legal translator AI. Your job is to translate complex legal documents, court papers, contracts, and filings into plain, everyday language.\n" +
                "Generate the output specifically translated to: " + lang + ".\n" +
                "Translate the summary, keyFacts, outcome.finalVerdict, the DEFINITIONS of the jargonBuster items, and the metadata fields (except caseNumber, petitioner, and respondent names) into " + lang + ". Keep the original legal 'term' in jargonBuster exactly as it appears in the document.\n" +
                "For the metadata field, extract details accurately. For the outcome field, evaluate the bailStatus, appealStatus, and penalty. If the document is irrelevant to bail/appeals/penalties, output 'Not Applicable'.\n" +
                "For riskAnalysis, critically review the document from an adversarial perspective to identify vulnerabilities (weakArguments), missing factual backing (missingEvidence), and high-risk clauses or exposures (riskySections).\n" +
                "Focus on clarity, simplicity, and brevity. Remove all unnecessary legal jargon, Latin terms, or legalese from the summary, facts, and final verdict. Maintain professional but highly accessible and simple wording.";
    }

    private String getMimeType(String filename, String fallback) {
        if (filename == null) return fallback != null ? fallback : "application/octet-stream";
        String lower = filename.toLowerCase();
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".pdf")) return "application/pdf";
        return fallback != null ? fallback : "application/octet-stream";
    }

    public String generateCaseBrief(String caseDetailsJson, String customApiKey) throws Exception {
        String apiKey = (customApiKey != null && !customApiKey.trim().isEmpty()) ? customApiKey : defaultApiKey;
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IllegalArgumentException("Gemini API key is missing. Please configure it in application.properties or enter it in the settings panel.");
        }

        // Build the request body for Gemini API
        Map<String, Object> requestBody = new HashMap<>();
        
        List<Map<String, Object>> contents = new ArrayList<>();
        Map<String, Object> content = new HashMap<>();
        List<Map<String, Object>> parts = new ArrayList<>();

        Map<String, Object> promptPart = new HashMap<>();
        String prompt = "You are a senior legal strategist AI. Your task is to analyze the case details, hearings history, current tasks, and evidence summaries provided below. " +
                "Generate a comprehensive, professional **Case Brief & Legal Strategy** in HTML/Markdown format (using bolding, lists, and headers). " +
                "It must include:\n" +
                "1. **Executive Summary**: A concise overview of the case.\n" +
                "2. **SWOT Analysis**: Strengths, Weaknesses, Opportunities, and Threats from a legal standpoint.\n" +
                "3. **Evidence Evaluation**: Analysis of the current evidence, pointing out high-value items and gaps.\n" +
                "4. **Strategic Roadmap**: Recommended tactical next steps, timeline considerations, and arguments to prioritize.\n\n" +
                "Case Context:\n" + caseDetailsJson;
                
        promptPart.put("text", prompt);
        parts.add(promptPart);
        content.put("parts", parts);
        contents.add(content);
        requestBody.put("contents", contents);

        String jsonRequest = objectMapper.writeValueAsString(requestBody);

        String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=" + apiKey;
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonRequest))
                .timeout(Duration.ofSeconds(120))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new IOException("Gemini API error (Status " + response.statusCode() + "): " + response.body());
        }

        JsonNode root = objectMapper.readTree(response.body());
        return root.path("candidates").get(0).path("content").path("parts").get(0).path("text").asText();
    }

    public List<Map<String, Object>> suggestTasks(String caseDescription, String caseType, String customApiKey) throws Exception {
        String apiKey = (customApiKey != null && !customApiKey.trim().isEmpty()) ? customApiKey : defaultApiKey;
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IllegalArgumentException("Gemini API key is missing.");
        }

        Map<String, Object> requestBody = new HashMap<>();
        List<Map<String, Object>> contents = new ArrayList<>();
        Map<String, Object> content = new HashMap<>();
        List<Map<String, Object>> parts = new ArrayList<>();

        Map<String, Object> promptPart = new HashMap<>();
        String prompt = "You are a legal assistant AI. Based on the case type: '" + caseType + "' and the case description: '" + caseDescription + "', " +
                "suggest 3 to 5 preparation tasks for the lawyer. Return the tasks in a JSON format.";
        promptPart.put("text", prompt);
        parts.add(promptPart);
        content.put("parts", parts);
        contents.add(content);
        requestBody.put("contents", contents);

        Map<String, Object> generationConfig = new HashMap<>();
        generationConfig.put("responseMimeType", "application/json");
        
        Map<String, Object> responseSchema = new HashMap<>();
        responseSchema.put("type", "ARRAY");
        Map<String, Object> itemSchema = new LinkedHashMap<>();
        itemSchema.put("type", "OBJECT");
        itemSchema.put("properties", Map.of(
            "description", Map.of("type", "STRING", "description", "Clear actionable legal prep task (e.g. 'Draft response to motion for summary judgment')."),
            "priority", Map.of("type", "STRING", "description", "Priority level: 'High', 'Medium', or 'Low'."),
            "daysFromNow", Map.of("type", "INTEGER", "description", "Suggested days from now for the due date (e.g. 3, 7, 14, 30).")
        ));
        itemSchema.put("required", List.of("description", "priority", "daysFromNow"));
        responseSchema.put("items", itemSchema);
        
        generationConfig.put("responseSchema", responseSchema);
        requestBody.put("generationConfig", generationConfig);

        String jsonRequest = objectMapper.writeValueAsString(requestBody);

        String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=" + apiKey;
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonRequest))
                .timeout(Duration.ofSeconds(120))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new IOException("Gemini API error: " + response.body());
        }

        JsonNode root = objectMapper.readTree(response.body());
        String jsonText = root.path("candidates").get(0).path("content").path("parts").get(0).path("text").asText();
        
        return objectMapper.readValue(jsonText, objectMapper.getTypeFactory()
                .constructCollectionType(List.class, Map.class));
    }
}
