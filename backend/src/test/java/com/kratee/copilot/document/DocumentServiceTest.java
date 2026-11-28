package com.kratee.copilot.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock DocumentRepository repository;
    @Mock FileStorageService storage;
    @InjectMocks DocumentService service;

    private MockMultipartFile pdf(String name) {
        return new MockMultipartFile("file", name, "application/pdf", "%PDF-1.7 content".getBytes());
    }

    private Document savedDoc(UUID id, Long ownerId) {
        Document d = new Document();
        d.setId(id);
        d.setOwnerId(ownerId);
        d.setFileName("a.pdf");
        return d;
    }

    @Test
    void upload_validPdf_savesRowAndStoresFile() throws IOException {
        when(repository.save(any(Document.class))).thenAnswer(inv -> {
            Document d = inv.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });

        DocumentResponse res = service.upload(1L, pdf("report.pdf"));

        assertEquals("report.pdf", res.fileName());
        assertEquals(DocumentStatus.UPLOADED, res.status());
        verify(storage).store(eq(res.id()), any());
    }

    @Test
    void upload_pathInFileName_keepsOnlyTheName() {
        when(repository.save(any(Document.class))).thenAnswer(inv -> {
            Document d = inv.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });

        DocumentResponse res = service.upload(1L, pdf("../../x.pdf"));

        assertEquals("x.pdf", res.fileName());
    }

    @Test
    void upload_wrongExtension_isRejected() {
        MockMultipartFile txt = new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes());

        assertThrows(InvalidFileException.class, () -> service.upload(1L, txt));

        verifyNoInteractions(repository, storage);
    }

    @Test
    void upload_fakePdf_isRejected() {
        MockMultipartFile fake = new MockMultipartFile("file", "fake.pdf", "application/pdf", "hello world".getBytes());

        assertThrows(InvalidFileException.class, () -> service.upload(1L, fake));

        verifyNoInteractions(repository, storage);
    }

    @Test
    void upload_emptyFile_isRejected() {
        MockMultipartFile empty = new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[0]);

        assertThrows(InvalidFileException.class, () -> service.upload(1L, empty));

        verifyNoInteractions(repository, storage);
    }

    @Test
    void upload_storageFails_removesTheRow() throws IOException {
        when(repository.save(any(Document.class))).thenAnswer(inv -> {
            Document d = inv.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });
        doThrow(new IOException("disk full")).when(storage).store(any(), any());

        assertThrows(IllegalStateException.class, () -> service.upload(1L, pdf("a.pdf")));

        verify(repository).delete(any(Document.class));
    }

    @Test
    void list_returnsOnlyTheOwnersDocuments() {
        when(repository.findAllByOwnerIdOrderByCreatedAtDesc(1L))
                .thenReturn(List.of(savedDoc(UUID.randomUUID(), 1L)));

        List<DocumentResponse> result = service.list(1L);

        assertEquals(1, result.size());
        assertEquals("a.pdf", result.get(0).fileName());
    }

    @Test
    void delete_ownDocument_removesFileAndRow() throws IOException {
        UUID id = UUID.randomUUID();
        Document doc = savedDoc(id, 1L);
        when(repository.findByIdAndOwnerId(id, 1L)).thenReturn(Optional.of(doc));

        service.delete(1L, id);

        verify(storage).delete(id);
        verify(repository).delete(doc);
    }

    @Test
    void delete_someoneElsesDocument_throwsNotFound() {
        UUID id = UUID.randomUUID();
        when(repository.findByIdAndOwnerId(id, 2L)).thenReturn(Optional.empty());

        assertThrows(DocumentNotFoundException.class, () -> service.delete(2L, id));

        verifyNoInteractions(storage);
        verify(repository, never()).delete(any(Document.class));
    }
}