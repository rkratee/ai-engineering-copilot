package com.kratee.copilot.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DocxTextExtractorTest {

    private final DocxTextExtractor extractor = new DocxTextExtractor();

    @Test
    void extractsParagraphTextAsSinglePage(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("sample.docx");
        try (XWPFDocument doc = new XWPFDocument();
             OutputStream out = Files.newOutputStream(file)) {
            doc.createParagraph().createRun().setText("Hello Word");
            doc.write(out);
        }

        List<PageText> pages = extractor.extract(file);

        assertEquals(1, pages.size());
        assertEquals(1, pages.get(0).page());
        assertTrue(pages.get(0).text().contains("Hello Word"));
    }

    @Test
    void emptyDocumentGivesNoPages(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("empty.docx");
        try (XWPFDocument doc = new XWPFDocument();
             OutputStream out = Files.newOutputStream(file)) {
            doc.write(out);
        }

        assertTrue(extractor.extract(file).isEmpty());
    }
}