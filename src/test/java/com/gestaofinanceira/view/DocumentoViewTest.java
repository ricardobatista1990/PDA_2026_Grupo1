package com.gestaofinanceira.view;

import com.gestaofinanceira.service.lerpdf.RegistoFaturaService.ReferenciaPdf;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DocumentoViewTest {
    @Test
    void soAbreUmaReferenciaLocalCompativelComOPdf(@TempDir Path pasta) throws IOException {
        var pdf = pasta.resolve("fatura.pdf");
        var referencia = new ReferenciaPdf(1L, "fatura.pdf", pdf.toString());
        assertNull(DocumentoView.caminhoLocal(referencia));
        assertNull(DocumentoView.caminhoLocal(new ReferenciaPdf(1L, "fatura.pdf", "fatura.pdf")));

        try (var documento = new PDDocument()) {
            documento.addPage(new PDPage());
            documento.save(pdf.toFile());
        }
        assertEquals(pdf, DocumentoView.caminhoLocal(referencia));
        assertNull(DocumentoView.caminhoLocal(new ReferenciaPdf(1L, "outra.pdf", pdf.toString())));
        Files.writeString(pdf, "Texto sem cabeçalho PDF");
        assertNull(DocumentoView.caminhoLocal(referencia));
    }
}
