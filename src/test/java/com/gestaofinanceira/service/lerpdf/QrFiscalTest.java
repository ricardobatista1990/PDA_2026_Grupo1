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
    void leQrDoPdfMesmoComClienteAntesDoEmitente(@TempDir Path pasta) throws Exception {
        var pdf = pasta.resolve("fatura.pdf");
        try (var doc = new PDDocument()) {
            adicionarQr(doc, QR);
            doc.save(pdf.toFile());
        }
        var servico = new OcrService(p -> "NIF: 501964843\nData do serviço: 24/03/2026\nTotal líquido 116,30", p -> "");
        var proposta = servico.lerFatura(pdf);
        assertEquals("509442013", proposta.getNif());
        assertEquals(LocalDate.of(2026, 3, 12), proposta.getData());
        assertEquals(new BigDecimal("143.05"), proposta.getTotal());
        assertNull(proposta.getNomeComercial());
        assertEquals("509442013", new OcrService(p -> "", p -> "").lerFatura(pdf).getNif());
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
        var servico = new OcrService(p -> "", p -> "");
        var pdf = pasta.resolve("varias.pdf");
        try (var doc = new PDDocument()) {
            for (int i = 0; i < 3; i++) doc.addPage(new PDPage());
            adicionarQr(doc, QR);
            doc.getPage(3).setRotation(270);
            doc.save(pdf.toFile());
            assertEquals("509442013", servico.lerFatura(pdf).getNif());
            adicionarQr(doc, QR);
            doc.save(pdf.toFile());
            assertEquals("509442013", servico.lerFatura(pdf).getNif());
            adicionarQr(doc, QR.replace("FR A/1", "FR A/2"));
            doc.save(pdf.toFile());
            assertThrows(IllegalArgumentException.class, () -> servico.lerFatura(pdf));
        }
    }

    @Test
    void reconheceRodapesSemConfundirOCliente() {
        String rodape = "Exemplo, S.A. - NIPC e Matrícula na CRC n.º 509442013 - Capital Social: 5000 Euros";
        assertEquals("509442013", OcrService.procurarNif(rodape));
        assertNull(OcrService.procurarNif("Cliente " + rodape));
        String bloco = "NIF: 509 442 013\nCapital social: 5000\nConservatória: Reg nº 10 CRC Faro";
        assertEquals("509442013", OcrService.procurarNif(bloco));
        assertNull(OcrService.procurarNif("Cliente\n" + bloco));
        assertEquals(new BigDecimal("24.60"), OcrService.procurarTotal("Total 24,60 €\nIVA total 4,60 €"));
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
    void recuperaCamposDeTextoQuandoNaoHaQr() {
        assertEquals("509442013", OcrService.procurarNif("Cons. Reg. Comercial: Porto - 509442013\nNIF: PT509442013\nCliente\nNIF: 501964843"));
        assertEquals(LocalDate.of(2026, 3, 12), OcrService.procurarData("Data de Emissão: 2026/03/12\nServiço 24/03/2026"));
        assertEquals(new BigDecimal("143.05"), OcrService.procurarTotal("Total Pago:\n143,05€\nTotal Sem IVA: 116,30€"));
        assertEquals(new BigDecimal("67.72"), OcrService.procurarTotal("CIVA    TOTAL 67,72 €\n63,89 € Subtotal"));
    }
}
