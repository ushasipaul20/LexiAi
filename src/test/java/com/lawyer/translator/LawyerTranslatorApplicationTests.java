package com.lawyer.translator;

import com.lawyer.translator.service.DocumentParserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class LawyerTranslatorApplicationTests {

    @Autowired
    private DocumentParserService parserService;

    @Test
    void contextLoads() {
        assertNotNull(parserService);
    }

    @Test
    void testIsImageFile() {
        assertTrue(parserService.isImageFile("test.png"));
        assertTrue(parserService.isImageFile("test.jpg"));
        assertTrue(parserService.isImageFile("test.jpeg"));
        assertFalse(parserService.isImageFile("test.pdf"));
        assertFalse(parserService.isImageFile("test.docx"));
        assertFalse(parserService.isImageFile(null));
    }

    @Test
    void testExtractTextInvalidFormat() {
        assertThrows(IllegalArgumentException.class, () -> {
            parserService.extractText("test.doc", new byte[0]);
        });
    }

    @Test
    void testExtractTextEmptyForUnknown() throws IOException {
        String text = parserService.extractText("test.txt", new byte[0]);
        assertEquals("", text);
    }
}
