package com.gestaofinanceira.service.lerpdf;

import java.awt.image.BufferedImage;
import java.nio.file.Path;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

public final class FaturaPdfTeste {
    static final String QR = "A:509442013*B:501964843*C:PT*D:FR*E:N*F:20260312*G:FR A/1*O:143.05";

    private FaturaPdfTeste() {}

    public static Path criar(Path pasta, String linha) throws Exception {
        Path pdf = pasta.resolve("servicos.pdf");
        try (PDDocument doc = new PDDocument()) {
            adicionarQr(doc, QR);
            try (PDPageContentStream texto = new PDPageContentStream(doc, doc.getPage(0),
                    PDPageContentStream.AppendMode.APPEND, true, true)) {
                texto.beginText();
                texto.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                texto.newLineAtOffset(45, 600);
                texto.showText(linha);
                texto.endText();
            }
            doc.save(pdf.toFile());
        }
        return pdf;
    }

    static void adicionarQr(PDDocument doc, String dados) throws Exception {
        BitMatrix matriz = new QRCodeWriter().encode(dados, BarcodeFormat.QR_CODE, 300, 300);
        BufferedImage img = new BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 300; x++) {
            for (int y = 0; y < 300; y++) img.setRGB(x, y, matriz.get(x, y) ? 0 : 0xffffff);
        }
        PDPage pagina = new PDPage();
        doc.addPage(pagina);
        try (PDPageContentStream stream = new PDPageContentStream(doc, pagina)) {
            stream.drawImage(LosslessFactory.createFromImage(doc, img), 40, 35, 130, 130);
        }
    }
}
