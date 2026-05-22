package com.lawyer.translator.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;

@Service
public class DocumentParserService {

    public String extractText(String filename, byte[] contentBytes) throws IOException {
        if (filename == null) {
            return "";
        }
        String lower = filename.toLowerCase();
        if (lower.endsWith(".pdf")) {
            return extractTextFromPdf(contentBytes);
        } else if (lower.endsWith(".docx")) {
            return extractTextFromDocx(contentBytes);
        } else if (lower.endsWith(".doc")) {
            throw new IllegalArgumentException("Old Word format (.doc) not supported. Please use .docx or upload a PDF/image.");
        }
        // For images or unknown formats, return empty to trigger multimodal analysis.
        return "";
    }

    private String extractTextFromPdf(byte[] bytes) throws IOException {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);
            return text == null ? "" : text.trim();
        }
    }

    private String extractTextFromDocx(byte[] bytes) throws IOException {
        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
             XWPFDocument document = new XWPFDocument(bais);
             XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
            String text = extractor.getText();
            return text == null ? "" : text.trim();
        }
    }
    
    public boolean isImageFile(String filename) {
        if (filename == null) return false;
        String lower = filename.toLowerCase();
        return lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") 
            || lower.endsWith(".gif") || lower.endsWith(".bmp") || lower.endsWith(".webp");
    }
}
