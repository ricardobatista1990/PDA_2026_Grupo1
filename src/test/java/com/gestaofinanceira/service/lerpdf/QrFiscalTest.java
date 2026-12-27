package com.gestaofinanceira.service.lerpdf;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static com.gestaofinanceira.service.lerpdf.FaturaPdfTeste.QR;
import static com.gestaofinanceira.service.lerpdf.FaturaPdfTeste.adicionarQr;
import static org.junit.jupiter.api.Assertions.*;

class QrFiscalTest {

    @Test
    void leEmitenteDoQrEmVezDoCliente(@TempDir Path pasta) throws Exception {
        Path pdf = pasta.resolve("fatura.pdf");
        try (PDDocument doc = new PDDocument()) {
            adicionarQr(doc, QR);
            doc.save(pdf.toFile());
        }
        LeituraFatura proposta = LeituraFatura.lerFatura(pdf);
        assertEquals("509442013", proposta.getNif());
        assertEquals(LocalDate.of(2026, 3, 12), proposta.getData());
        assertEquals(new BigDecimal("143.05"), proposta.getTotal());
        assertNull(proposta.getNomeComercial());
    }

    @Test
    void leServicosSemSubstituirOsDadosFiscaisDoQr(@TempDir Path pasta) throws Exception {
        Path pdf = FaturaPdfTeste.criar(pasta, "Website 1,00 un 590,00   Shooting fotográfico");
        LeituraFatura leitura = LeituraFatura.lerFatura(pdf);
        assertEquals("Serviços de design e fotografia", leitura.getIndicioRubrica());
        assertEquals("509442013", leitura.getNif());
        assertEquals(new BigDecimal("143.05"), leitura.getTotal());
        assertEquals(LocalDate.of(2026, 3, 12), leitura.getData());
        assertNull(leitura.getNomeComercial());
    }

    @Test
    void textoAmbiguoNaoInvalidaQr(@TempDir Path pasta) throws Exception {
        LeituraFatura leitura = LeituraFatura.lerFatura(FaturaPdfTeste.criar(pasta, "ISBN e consumo de água"));
        assertNull(leitura.getIndicioRubrica());
        assertEquals(LeituraFatura.ORIGEM_QR, leitura.getOrigem());
    }

    @Test
    void verificaTodasAsPaginasEDistingueDuplicados(@TempDir Path pasta) throws Exception {
        Path pdf = pasta.resolve("varias.pdf");
        try (PDDocument doc = new PDDocument()) {
            for (int i = 0; i < 3; i++) doc.addPage(new PDPage());
            adicionarQr(doc, QR);
            doc.getPage(3).setRotation(270);
            doc.save(pdf.toFile());
            assertEquals("509442013", LeituraFatura.lerFatura(pdf).getNif());
            adicionarQr(doc, QR);
            doc.save(pdf.toFile());
            assertEquals("509442013", LeituraFatura.lerFatura(pdf).getNif());
            adicionarQr(doc, QR.replace("FR A/1", "FR A/2"));
            doc.save(pdf.toFile());
            assertThrows(IllegalArgumentException.class, () -> LeituraFatura.lerFatura(pdf));
        }
    }

    @Test
    void rejeitaQrInvalidoSemPromoverNifDoCliente() {
        assertTrue(QrFiscal.interpretar(QR.replace("509442013", "509442014")).isEmpty());
        assertTrue(QrFiscal.interpretar(QR.replace("20260312", "20260230")).isEmpty());
        assertTrue(QrFiscal.interpretar(QR.replace("E:N", "E:A")).isEmpty());
        assertTrue(QrFiscal.interpretar(QR + "*A:501964843").isEmpty());
        assertTrue(QrFiscal.interpretar("https://example.org").isEmpty());
    }


    @Test
    void ignoraTextoMesmoComDadosCompletosSemQr(@TempDir Path pasta) throws Exception {
        Path pdf = pasta.resolve("sem-qr.pdf");
        try (PDDocument doc = new PDDocument()) {
            PDPage pagina = new PDPage();
            doc.addPage(pagina);
            try (PDPageContentStream texto = new PDPageContentStream(doc, pagina)) {
                texto.beginText();
                texto.setFont(new org.apache.pdfbox.pdmodel.font.PDType1Font(
                        org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA), 12);
                texto.newLineAtOffset(40, 700);
                texto.showText("NIF: 509442013  Data: 12/03/2026  Total 143,05");
                texto.endText();
            }
            doc.save(pdf.toFile());
        }
        LeituraFatura proposta = LeituraFatura.lerFatura(pdf);
        assertTrue(proposta.isManual());
        assertNull(proposta.getNif());
        assertNull(proposta.getTotal());
        assertNull(proposta.getData());
    }
}
