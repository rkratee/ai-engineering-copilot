package com.kratee.copilot.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TextExtractorTest {

    @Mock
    private PdfTextExtractor pdfExtractor;

    @Mock
    private DocxTextExtractor docxExtractor;

    @InjectMocks
    private TextExtractor textExtractor;

    private final Path file = Path.of("stored-file");

    @Test
    void pdfNameGoesToPdfExtractor() throws Exception {
        List<PageText> expected = List.of(new PageText(1, "pdf text"));
        when(pdfExtractor.extract(file)).thenReturn(expected);

        assertEquals(expected, textExtractor.extract(file, "Report.PDF"));
        verify(pdfExtractor).extract(file);
    }

    @Test
    void docxNameGoesToDocxExtractor() throws Exception {
        List<PageText> expected = List.of(new PageText(1, "word text"));
        when(docxExtractor.extract(file)).thenReturn(expected);

        assertEquals(expected, textExtractor.extract(file, "notes.docx"));
        verify(docxExtractor).extract(file);
    }

    @Test
    void unknownTypeThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> textExtractor.extract(file, "image.png"));
    }
}