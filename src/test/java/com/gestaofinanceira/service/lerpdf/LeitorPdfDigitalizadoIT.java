package com.gestaofinanceira.service.lerpdf;

import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Testa os dois tipos de fatura localmente. O teste de imagem requer Tesseract e o idioma por. */
class LeitorPdfDigitalizadoIT {
    @Test
    void leTextoDoPdfSemRecorrerAoTesseract(@TempDir Path pasta) throws Exception {
        var ficheiro = pasta.resolve("fatura-digital.pdf");
        try (var pdf = new PDDocument()) {
            var pagina = new PDPage();
            pdf.addPage(pagina);
            try (var texto = new PDPageContentStream(pdf, pagina)) {
                texto.beginText();
                texto.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                texto.newLineAtOffset(60, 700);
                texto.showText("NIF do fornecedor: 509442013");
                texto.newLineAtOffset(0, -20);
                texto.showText("Data: 16/12/2026");
                texto.newLineAtOffset(0, -20);
                texto.showText("Total a pagar: 123,45 EUR");
                texto.endText();
            }
            pdf.save(ficheiro.toFile());
        }
        var leitor = new OcrService(new LeitorPdfDigital(), new LeitorPdfDigitalizado());
        var leitura = leitor.lerFatura(ficheiro);
        assertEquals(LeituraFatura.ORIGEM_DIGITAL, leitura.getOrigem());
        assertEquals("509442013", leitura.getNif());
        assertEquals(LocalDate.of(2026, 12, 16), leitura.getData());
        assertEquals(new BigDecimal("123.45"), leitura.getTotal());
    }

    @Test
    void leFaturaSemCamadaDeTexto(@TempDir Path pasta) throws Exception {
        Path ficheiro = pasta.resolve("fatura.pdf");
        var imagem = new BufferedImage(1224, 1584, BufferedImage.TYPE_INT_RGB);
        var desenho = imagem.createGraphics();
        try {
            desenho.setColor(Color.WHITE);
            desenho.fillRect(0, 0, imagem.getWidth(), imagem.getHeight());
            desenho.setColor(Color.BLACK);
            desenho.setFont(new Font("SansSerif", Font.PLAIN, 40));
            desenho.drawString("FATURA DE TESTE", 100, 90);
            desenho.drawString("Nexperience, Unipessoal, Lda", 100, 185);
            desenho.drawString("NIF do fornecedor: 509442013", 100, 280);
            desenho.drawString("Data: 16/12/2026", 100, 375);
            desenho.drawString("Total a pagar: 123,45 EUR", 100, 470);
        } finally {
            desenho.dispose();
        }
        try (var pdf = new PDDocument()) {
            var pagina = new PDPage();
            pdf.addPage(pagina);
            try (var conteudo = new PDPageContentStream(pdf, pagina)) {
                conteudo.drawImage(LosslessFactory.createFromImage(pdf, imagem), 0, 0, 612, 792);
            }
            pdf.save(ficheiro.toFile());
        }

        var leitor = new OcrService(new LeitorPdfDigital(), new LeitorPdfDigitalizado());
        var leitura = leitor.lerFatura(ficheiro);
        assertEquals(LeituraFatura.ORIGEM_OCR, leitura.getOrigem(), "Verifica o Tesseract e o idioma por.");
        assertEquals("509442013", leitura.getNif());
        assertEquals(LocalDate.of(2026, 12, 16), leitura.getData());
        assertEquals(new BigDecimal("123.45"), leitura.getTotal());
    }
}
