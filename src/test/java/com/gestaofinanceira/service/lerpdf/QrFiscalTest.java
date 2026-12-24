package com.gestaofinanceira.service.lerpdf;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class QrFiscalTest {
    private static final String QR = "A:509442013*B:501964843*C:PT*D:FR*E:N*F:20260312*G:FR A/1*O:143.05";

    @Test
    void leEmitenteDoQrEmVezDoCliente(@TempDir Path pasta) throws Exception {
        var pdf = pasta.resolve("fatura.pdf");
        try (var doc = new PDDocument()) {
            adicionarQr(doc, QR);
            doc.save(pdf.toFile());
        }
        var proposta = LeituraFatura.lerFatura(pdf);
        assertEquals("509442013", proposta.getNif());
        assertEquals(LocalDate.of(2026, 3, 12), proposta.getData());
        assertEquals(new BigDecimal("143.05"), proposta.getTotal());
        assertNull(proposta.getNomeComercial());
    }

    private static void adicionarQr(PDDocument doc, String dados) throws Exception {
        var matriz = new QRCodeWriter().encode(dados, BarcodeFormat.QR_CODE, 300, 300);
        var img = new BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 300; x++) {
            for (int y = 0; y < 300; y++) img.setRGB(x, y, matriz.get(x, y) ? 0 : 0xffffff);
        }
        var pagina = new PDPage();
        doc.addPage(pagina);
        try (var stream = new PDPageContentStream(doc, pagina)) {
            stream.drawImage(LosslessFactory.createFromImage(doc, img), 40, 35, 130, 130);
        }
    }

    @Test
    void verificaTodasAsPaginasEDistingueDuplicados(@TempDir Path pasta) throws Exception {
        var pdf = pasta.resolve("varias.pdf");
        try (var doc = new PDDocument()) {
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
        var pdf = pasta.resolve("sem-qr.pdf");
        try (var doc = new PDDocument()) {
            var pagina = new PDPage();
            doc.addPage(pagina);
            try (var texto = new PDPageContentStream(doc, pagina)) {
                texto.beginText();
                texto.setFont(new org.apache.pdfbox.pdmodel.font.PDType1Font(
                        org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA), 12);
                texto.newLineAtOffset(40, 700);
                texto.showText("NIF: 509442013  Data: 12/03/2026  Total 143,05");
                texto.endText();
            }
            doc.save(pdf.toFile());
        }
        var proposta = LeituraFatura.lerFatura(pdf);
        assertTrue(proposta.isManual());
        assertNull(proposta.getNif());
        assertNull(proposta.getTotal());
        assertNull(proposta.getData());
    }
}
