package com.kratee.copilot.document;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;

@Service
public class TextExtractor {

    private final PdfTextExtractor pdfExtractor;
    private final DocxTextExtractor docxExtractor;

    public TextExtractor(PdfTextExtractor pdfExtractor, DocxTextExtractor docxExtractor) {
        this.pdfExtractor = pdfExtractor;
        this.docxExtractor = docxExtractor;
    }

    public List<PageText> extract(Path file, String originalName) throws IOException {
        String name = originalName.toLowerCase(Locale.ROOT);
        if (name.endsWith(".pdf")) {
            return pdfExtractor.extract(file);
        }
        if (name.endsWith(".docx")) {
            return docxExtractor.extract(file);
        }
        throw new IllegalArgumentException("Unsupported file type: " + originalName);
    }
}