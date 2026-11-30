package com.kratee.copilot.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PdfTextExtractorTest {

    @TempDir Path tmp;
    private final PdfTextExtractor extractor = new PdfTextExtractor();

    private Path makePdf(String... pages) throws IOException {
        Path file = tmp.resolve("test.pdf");
        try (PDDocument doc = new PDDocument()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            for (String text : pages) {
                PDPage page = new PDPage();
                doc.addPage(page);
                try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                    cs.beginText();
                    cs.setFont(font, 12);
                    cs.newLineAtOffset(50, 700);
                    cs.showText(text);
                    cs.endText();
                }
            }
            doc.save(file.toFile());
        }
        return file;
    }

    @Test
    void extractsTextPageByPage() throws IOException {
        List<PageText> result = extractor.extract(makePdf("First page text", "Second page text"));

        assertEquals(2, result.size());
        assertEquals(1, result.get(0).page());
        assertTrue(result.get(0).text().contains("First page"));
        assertEquals(2, result.get(1).page());
        assertTrue(result.get(1).text().contains("Second page"));
    }

    @Test
    void skipsBlankPages() throws IOException {
        List<PageText> result = extractor.extract(makePdf("Hello", "", "World"));

        assertEquals(2, result.size());
        assertEquals(3, result.get(1).page());
    }
}