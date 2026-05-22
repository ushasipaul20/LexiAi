package com.lawyer.translator.controller;

import com.lawyer.translator.model.AnalysisResult;
import com.lawyer.translator.service.DocumentParserService;
import com.lawyer.translator.service.GeminiService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;
import java.util.Map;

@Controller
public class DocumentController {

    private final DocumentParserService parserService;
    private final GeminiService geminiService;

    public DocumentController(DocumentParserService parserService, GeminiService geminiService) {
        this.parserService = parserService;
        this.geminiService = geminiService;
    }

    @GetMapping("/")
    public String index(Model model, Principal principal) {
        if (principal != null) {
            model.addAttribute("userEmail", principal.getName());
        }
        return "index";
    }

    @PostMapping("/api/documents/analyze")
    @ResponseBody
    public ResponseEntity<?> analyzeDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "apiKey", required = false) String apiKey,
            @RequestParam(value = "language", required = false, defaultValue = "English") String language) {
        try {
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "The uploaded file is empty."));
            }

            String filename = file.getOriginalFilename();
            String contentType = file.getContentType();
            byte[] fileBytes = file.getBytes();

            // 1. Check if we should parse text locally
            String extractedText = "";
            boolean isImage = parserService.isImageFile(filename);
            
            if (!isImage) {
                try {
                    extractedText = parserService.extractText(filename, fileBytes);
                } catch (Exception e) {
                    // Fall back to sending raw file bytes (e.g. for scanned PDFs) if parsing fails
                    extractedText = "";
                }
            }

            // 2. Call Gemini service
            AnalysisResult result = geminiService.analyzeDocument(
                    extractedText,
                    fileBytes,
                    filename,
                    contentType,
                    apiKey,
                    language
            );

            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "An error occurred during analysis: " + e.getMessage()));
        }
    }
}
